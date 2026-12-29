package com.ticket.event.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ticket.common.exception.BizException;
import com.ticket.common.result.R;
import com.ticket.common.vo.SeatVO;
import com.ticket.common.vo.TicketLevelVO;
import com.ticket.event.constant.SeatAreaConstant;
import com.ticket.event.dto.EventCreateDTO;
import com.ticket.event.dto.SeatGenerateDTO;
import com.ticket.event.dto.SessionCreateDTO;
import com.ticket.event.dto.TicketLevelCreateDTO;
import com.ticket.event.entity.Event;
import com.ticket.event.entity.EventSession;
import com.ticket.event.entity.Seat;
import com.ticket.event.entity.TicketLevel;
import com.ticket.event.mapper.EventMapper;
import com.ticket.event.mapper.EventSessionMapper;
import com.ticket.event.mapper.SeatMapper;
import com.ticket.event.mapper.TicketLevelMapper;
import com.ticket.event.feign.OrderFeignClient;
import com.ticket.event.service.EventService;
import com.ticket.event.service.EventStatusService;
import com.ticket.event.vo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class EventServiceImpl implements EventService {

    private final EventMapper eventMapper;
    private final EventSessionMapper sessionMapper;
    private final TicketLevelMapper ticketLevelMapper;
    private final SeatMapper seatMapper;
    private final StringRedisTemplate redisTemplate;
    private final EventStatusService eventStatusService;
    private final RocketMQTemplate rocketMQTemplate;
    private final OrderFeignClient orderFeignClient;

    // ==================== 活动管理 ====================

    @Override
    public Page<EventListVO> listEvents(Integer page, Integer size, Integer category, String city, String keyword) {
        Page<Event> eventPage = new Page<>(page, size);
        LambdaQueryWrapper<Event> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Event::getStatus, 1); // 只查已上架
        if (category != null) {
            wrapper.eq(Event::getCategory, category);
        }
        if (StringUtils.hasText(city)) {
            wrapper.eq(Event::getCity, city);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Event::getTitle, keyword);
        }
        wrapper.orderByDesc(Event::getCreateTime);

        Page<Event> result = eventMapper.selectPage(eventPage, wrapper);

        // 转换为VO
        Page<EventListVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(event -> {
            EventListVO vo = new EventListVO();
            BeanUtils.copyProperties(event, vo);
            // 查最低票价
            List<TicketLevel> levels = ticketLevelMapper.selectList(
                    new LambdaQueryWrapper<TicketLevel>()
                            .inSql(TicketLevel::getSessionId,
                                    "SELECT id FROM t_event_session WHERE event_id = " + event.getId())
                            .orderByAsc(TicketLevel::getPrice)
                            .last("LIMIT 1"));
            if (!levels.isEmpty()) {
                vo.setMinPrice(levels.get(0).getPrice());
            }
            return vo;
        }).collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public EventDetailVO getEventDetail(Long eventId) {
        Event event = eventMapper.selectById(eventId);
        if (event == null) {
            throw new BizException("活动不存在");
        }

        EventDetailVO detail = new EventDetailVO();
        BeanUtils.copyProperties(event, detail);

        // 查场次
        List<EventSession> sessions = sessionMapper.selectList(
                new LambdaQueryWrapper<EventSession>()
                        .eq(EventSession::getEventId, eventId)
                        .orderByAsc(EventSession::getShowTime));

        List<SessionDetailVO> sessionVOs = sessions.stream().map(session -> {
            SessionDetailVO svo = new SessionDetailVO();
            BeanUtils.copyProperties(session, svo);
            // 查该场次下的票档（只查有效票档）
            List<TicketLevel> levels = ticketLevelMapper.selectList(
                    new LambdaQueryWrapper<TicketLevel>()
                            .eq(TicketLevel::getSessionId, session.getId())
                            .eq(TicketLevel::getStatus, 1)); // 有效
            svo.setTicketLevels(levels.stream().map(level -> {
                TicketLevelVO lvo = new TicketLevelVO();
                BeanUtils.copyProperties(level, lvo);
                // 可用库存 = 可选座位数
                lvo.setAvailableStock(countAvailableStock(level.getId()));
                // 前端编辑用：seatCount = totalStock, area 从座位表取
                lvo.setSeatCount(level.getTotalStock());
                lvo.setArea(getAreaForLevel(level.getId()));
                return lvo;
            }).collect(Collectors.toList()));
            return svo;
        }).collect(Collectors.toList());

        detail.setSessions(sessionVOs);
        return detail;
    }

    @Override
    public Long createEvent(EventCreateDTO dto) {
        Event event = new Event();
        BeanUtils.copyProperties(dto, event);
        event.setStatus(0); // 草稿
        eventMapper.insert(event);
        log.info("活动创建成功: id={}, title={}", event.getId(), event.getTitle());
        return event.getId();
    }

    @Override
    public void onShelf(Long eventId) {
        Event event = eventMapper.selectById(eventId);
        if (event == null) {
            throw new BizException("活动不存在");
        }
        event.setStatus(1);
        eventMapper.updateById(event);
        log.info("活动上架: id={}", eventId);
    }

    @Override
    public void offShelf(Long eventId) {
        // 1. 并发保护：Redis分布式锁，防止多人重复执行下架
        String lockKey = "event:offshelf:lock:" + eventId;
        Boolean locked = redisTemplate.opsForValue().setIfAbsent(lockKey, "1", 30, java.util.concurrent.TimeUnit.SECONDS);
        if (Boolean.FALSE.equals(locked)) {
            throw new BizException("活动下架操作正在进行中，请勿重复操作");
        }

        try {
            // 2. 事务内：更新活动状态为下架（通过独立 Service 保证事务生效）
            eventStatusService.updateEventStatusToOffShelf(eventId);

            // 3. Feign 直接调用 Order 服务处理订单（取消待支付 + 标记待退款）
            try {
                orderFeignClient.adminCancelPendingOrders(eventId);
                log.info("活动下架取消待支付订单: eventId={}", eventId);
            } catch (Exception e) {
                log.error("活动下架取消待支付订单失败: eventId={}", eventId, e);
            }
            try {
                orderFeignClient.adminMarkOrdersPendingRefund(eventId, "活动下架自动退票");
                log.info("活动下架标记待退款订单: eventId={}", eventId);
            } catch (Exception e) {
                log.error("活动下架标记待退款订单失败: eventId={}", eventId, e);
            }

            log.info("活动下架完成: id={}", eventId);
        } finally {
            // 释放锁
            redisTemplate.delete(lockKey);
        }
    }

    // ==================== 场次管理 ====================

    @Override
    public Long addSession(SessionCreateDTO dto) {
        Event event = eventMapper.selectById(dto.getEventId());
        if (event == null) {
            throw new BizException("活动不存在");
        }
        EventSession session = new EventSession();
        BeanUtils.copyProperties(dto, session);
        session.setStatus(1); // 可售
        sessionMapper.insert(session);
        log.info("场次添加成功: id={}, eventId={}", session.getId(), dto.getEventId());
        return session.getId();
    }

    @Override
    public SessionDetailVO getSessionDetail(Long sessionId) {
        EventSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException("场次不存在");
        }
        SessionDetailVO vo = new SessionDetailVO();
        BeanUtils.copyProperties(session, vo);
        // 查询该场次下的票档（只查有效票档）
        List<TicketLevel> levels = ticketLevelMapper.selectList(
                new LambdaQueryWrapper<TicketLevel>()
                        .eq(TicketLevel::getSessionId, sessionId)
                        .eq(TicketLevel::getStatus, 1)); // 有效
        List<TicketLevelVO> levelVOs = levels.stream().map(level -> {
            TicketLevelVO levelVO = new TicketLevelVO();
            BeanUtils.copyProperties(level, levelVO);
            // 可用库存 = 可选座位数
            levelVO.setAvailableStock(countAvailableStock(level.getId()));
            // 前端编辑用：seatCount = totalStock, area 从座位表取
            levelVO.setSeatCount(level.getTotalStock());
            levelVO.setArea(getAreaForLevel(level.getId()));
            return levelVO;
        }).collect(Collectors.toList());
        vo.setTicketLevels(levelVOs);
        return vo;
    }

    // ==================== 票档管理 ====================

    @Override
    @Transactional
    public Long addTicketLevel(TicketLevelCreateDTO dto) {
        EventSession session = sessionMapper.selectById(dto.getSessionId());
        if (session == null) {
            throw new BizException("场次不存在");
        }
        // 校验：活动已下架不允许新增票档
        Event event = eventMapper.selectById(session.getEventId());
        if (event != null && event.getStatus() == 2) {
            throw new BizException("活动已下架，不允许新增票档");
        }
        // 校验区域必须是固定区域
        if (dto.getArea() == null || !SeatAreaConstant.AREAS.contains(dto.getArea())) {
            throw new BizException("请选择有效的区域");
        }
        if (dto.getSeatCount() == null || dto.getSeatCount() <= 0) {
            throw new BizException("座位数必须大于0");
        }

        // 创建票档：totalStock = availableStock = seatCount
        TicketLevel level = new TicketLevel();
        level.setSessionId(dto.getSessionId());
        level.setLevelName(dto.getLevelName() != null ? dto.getLevelName() : dto.getArea());
        level.setPrice(dto.getPrice());
        level.setTotalStock(dto.getSeatCount());
        level.setAvailableStock(dto.getSeatCount());
        level.setStatus(1); // 有效
        ticketLevelMapper.insert(level);

        // 自动生成座位
        generateSeatsForLevel(level.getId(), dto.getSessionId(), dto.getArea(), dto.getSeatCount());

        log.info("票档添加成功: id={}, area={}, seatCount={}", level.getId(), dto.getArea(), dto.getSeatCount());
        return level.getId();
    }

    @Override
    public List<String> getSeatAreas() {
        return SeatAreaConstant.AREAS;
    }

    // ==================== 座位图 ====================

    @Override
    public List<SeatVO> getSeatMap(Long sessionId, Long ticketLevelId) {
        LambdaQueryWrapper<Seat> wrapper = new LambdaQueryWrapper<>();
        if (sessionId != null) {
            wrapper.eq(Seat::getSessionId, sessionId);
        }
        if (ticketLevelId != null) {
            wrapper.eq(Seat::getTicketLevelId, ticketLevelId);
        }
        List<Seat> seats = seatMapper.selectList(wrapper);
        if (seats.isEmpty()) {
            return Collections.emptyList();
        }
        return seats.stream().map(seat -> {
            SeatVO vo = new SeatVO();
            BeanUtils.copyProperties(seat, vo);
            return vo;
        }).collect(Collectors.toList());
    }

    // ==================== Feign调用接口 ====================

    @Override
    public TicketLevelVO getTicketLevelInfo(Long ticketLevelId) {
        TicketLevel level = ticketLevelMapper.selectById(ticketLevelId);
        if (level == null) {
            throw new BizException("票档不存在");
        }
        // 校验票档是否有效（失效的票档不允许下单）
        if (level.getStatus() != null && level.getStatus() == 0) {
            throw new BizException("该票档已失效，无法购买");
        }
        TicketLevelVO vo = new TicketLevelVO();
        BeanUtils.copyProperties(level, vo);
        // 可用库存 = 可选座位数
        vo.setAvailableStock(countAvailableStock(ticketLevelId));
        return vo;
    }

    // ==================== 管理端 ====================

    @Override
    public Page<EventListVO> adminListEvents(Integer page, Integer size, String keyword, Integer status) {
        Page<Event> eventPage = new Page<>(page, size);
        LambdaQueryWrapper<Event> wrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            wrapper.eq(Event::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Event::getTitle, keyword);
        }
        wrapper.orderByDesc(Event::getCreateTime);

        Page<Event> result = eventMapper.selectPage(eventPage, wrapper);

        Page<EventListVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(event -> {
            EventListVO vo = new EventListVO();
            BeanUtils.copyProperties(event, vo);
            List<TicketLevel> levels = ticketLevelMapper.selectList(
                    new LambdaQueryWrapper<TicketLevel>()
                            .inSql(TicketLevel::getSessionId,
                                    "SELECT id FROM t_event_session WHERE event_id = " + event.getId())
                            .eq(TicketLevel::getStatus, 1) // 有效
                            .orderByAsc(TicketLevel::getPrice)
                            .last("LIMIT 1"));
            if (!levels.isEmpty()) {
                vo.setMinPrice(levels.get(0).getPrice());
            }
            return vo;
        }).collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public void updateEvent(Long id, EventCreateDTO dto) {
        Event event = eventMapper.selectById(id);
        if (event == null) {
            throw new BizException("活动不存在");
        }
        // 只覆盖传入的非空字段，避免编辑活动时把未传的字段（如开售/停售时间）清空
        if (dto.getTitle() != null) event.setTitle(dto.getTitle());
        if (dto.getDescription() != null) event.setDescription(dto.getDescription());
        if (dto.getPosterUrl() != null) event.setPosterUrl(dto.getPosterUrl());
        if (dto.getCategory() != null) event.setCategory(dto.getCategory());
        if (dto.getVenueName() != null) event.setVenueName(dto.getVenueName());
        if (dto.getCity() != null) event.setCity(dto.getCity());
        if (dto.getAddress() != null) event.setAddress(dto.getAddress());
        if (dto.getSaleStartTime() != null) event.setSaleStartTime(dto.getSaleStartTime());
        if (dto.getSaleEndTime() != null) event.setSaleEndTime(dto.getSaleEndTime());
        eventMapper.updateById(event);
        log.info("活动修改: id={}", id);
    }

    @Override
    public void deleteEvent(Long id) {
        Event event = eventMapper.selectById(id);
        if (event == null) {
            throw new BizException("活动不存在");
        }
        // 先处理所有关联订单（取消待支付 + 标记已支付待退款）
        try {
            orderFeignClient.adminCancelPendingOrders(id);
            orderFeignClient.adminMarkOrdersPendingRefund(id, "活动删除自动退票");
        } catch (Exception e) {
            log.error("删除活动处理订单失败: eventId={}", id, e);
        }
        // 删除关联场次和票档
        List<EventSession> sessions = sessionMapper.selectList(
                new LambdaQueryWrapper<EventSession>().eq(EventSession::getEventId, id));
        for (EventSession session : sessions) {
            ticketLevelMapper.delete(
                    new LambdaQueryWrapper<TicketLevel>().eq(TicketLevel::getSessionId, session.getId()));
        }
        sessionMapper.delete(
                new LambdaQueryWrapper<EventSession>().eq(EventSession::getEventId, id));
        eventMapper.deleteById(id);
        log.info("活动删除: id={}", id);
    }

    @Override
    public void deleteSession(Long sessionId) {
        EventSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException("场次不存在");
        }
        // 先处理该场次下所有票档的关联订单
        List<TicketLevel> levels = ticketLevelMapper.selectList(
                new LambdaQueryWrapper<TicketLevel>().eq(TicketLevel::getSessionId, sessionId));
        for (TicketLevel level : levels) {
            try {
                orderFeignClient.handleTicketLevelDelete(level.getId(), "场次删除自动退票");
            } catch (Exception e) {
                log.error("删除场次处理票档订单失败: levelId={}", level.getId(), e);
            }
        }
        // 删除关联票档
        ticketLevelMapper.delete(
                new LambdaQueryWrapper<TicketLevel>().eq(TicketLevel::getSessionId, sessionId));
        sessionMapper.deleteById(sessionId);
        log.info("场次删除: id={}", sessionId);
    }

    @Override
    public void deleteTicketLevel(Long levelId) {
        TicketLevel level = ticketLevelMapper.selectById(levelId);
        if (level == null) {
            throw new BizException("票档不存在");
        }
        // 先处理关联订单（取消待支付 + 标记已支付待退款）
        try {
            orderFeignClient.handleTicketLevelDelete(levelId, "票档删除自动退票");
        } catch (Exception e) {
            log.error("删除票档处理订单失败: levelId={}", levelId, e);
        }
        ticketLevelMapper.deleteById(levelId);
        log.info("票档删除: id={}", levelId);
    }

    // ==================== 座位管理 ====================

    @Override
    @Transactional
    public void generateSeats(SeatGenerateDTO dto) {
        EventSession session = sessionMapper.selectById(dto.getSessionId());
        if (session == null) {
            throw new BizException("场次不存在");
        }
        TicketLevel level = ticketLevelMapper.selectById(dto.getTicketLevelId());
        if (level == null) {
            throw new BizException("票档不存在");
        }

        int rows = dto.getRows() != null ? dto.getRows() : 10;
        int cols = dto.getCols() != null ? dto.getCols() : 10;
        String area = dto.getArea() != null ? dto.getArea() : level.getLevelName();

        // 先清除该票档已有座位
        seatMapper.delete(
                new LambdaQueryWrapper<Seat>().eq(Seat::getTicketLevelId, dto.getTicketLevelId()));
        // 清除同 session + area 下可能冲突的座位（唯一键: session_id + area + row_num + col_num）
        seatMapper.delete(new LambdaQueryWrapper<Seat>()
                .eq(Seat::getSessionId, dto.getSessionId())
                .eq(Seat::getArea, area));

        // 批量生成座位：行号用字母(A,B,C...)，列号用数字(1,2,3...)
        List<Seat> seats = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            String rowLabel = String.valueOf((char) ('A' + r));
            for (int c = 1; c <= cols; c++) {
                Seat seat = new Seat();
                seat.setSessionId(dto.getSessionId());
                seat.setTicketLevelId(dto.getTicketLevelId());
                seat.setArea(area);
                seat.setRowNum(rowLabel);
                seat.setColNum(String.valueOf(c));
                seat.setStatus(0); // 可选
                seats.add(seat);
            }
        }
        // 批量插入
        for (Seat seat : seats) {
            seatMapper.insert(seat);
        }
        // 自动同步总库存 = 座位总数，可用库存 = 可选座位数
        TicketLevel updateLevel = new TicketLevel();
        updateLevel.setId(dto.getTicketLevelId());
        updateLevel.setTotalStock(seats.size());
        updateLevel.setAvailableStock(seats.size());
        ticketLevelMapper.updateById(updateLevel);
        log.info("座位生成成功: area={}, rows={}, cols={}, total={}", area, rows, cols, seats.size());
    }

    /**
     * 为指定票档自动生成座位（内部方法）
     * 按近似方形布局排列：行数 = sqrt(seatCount)，列数 = ceil(seatCount/rows)
     */
    private void generateSeatsForLevel(Long ticketLevelId, Long sessionId, String area, int seatCount) {
        // 1. 清除该票档已有座位
        seatMapper.delete(new LambdaQueryWrapper<Seat>().eq(Seat::getTicketLevelId, ticketLevelId));
        // 2. 清除同 session + area 下可能冲突的座位（唯一键: session_id + area + row_num + col_num）
        seatMapper.delete(new LambdaQueryWrapper<Seat>()
                .eq(Seat::getSessionId, sessionId)
                .eq(Seat::getArea, area));

        // 计算行列：近似方形布局
        int rows = (int) Math.ceil(Math.sqrt(seatCount));
        int cols = (int) Math.ceil((double) seatCount / rows);

        List<Seat> seats = new ArrayList<>();
        int count = 0;
        for (int r = 0; r < rows && count < seatCount; r++) {
            String rowLabel = String.valueOf((char) ('A' + r));
            for (int c = 1; c <= cols && count < seatCount; c++) {
                Seat seat = new Seat();
                seat.setSessionId(sessionId);
                seat.setTicketLevelId(ticketLevelId);
                seat.setArea(area);
                seat.setRowNum(rowLabel);
                seat.setColNum(String.valueOf(c));
                seat.setStatus(0); // 可选
                seats.add(seat);
                count++;
            }
        }
        for (Seat seat : seats) {
            seatMapper.insert(seat);
        }
        log.info("自动生成座位: ticketLevelId={}, area={}, rows={}, cols={}, total={}",
                ticketLevelId, area, rows, cols, seats.size());
    }

    /**
     * 获取票档的区域名称（取第一个座位的area）
     */
    private String getAreaForLevel(Long ticketLevelId) {
        Seat seat = seatMapper.selectOne(
                new LambdaQueryWrapper<Seat>()
                        .eq(Seat::getTicketLevelId, ticketLevelId)
                        .isNotNull(Seat::getArea)
                        .ne(Seat::getArea, "")
                        .last("LIMIT 1"));
        return seat != null ? seat.getArea() : "";
    }

    @Override
    public List<SeatVO> getSeatsByLevel(Long ticketLevelId) {
        List<Seat> seats = seatMapper.selectList(
                new LambdaQueryWrapper<Seat>()
                        .eq(Seat::getTicketLevelId, ticketLevelId)
                        .orderByAsc(Seat::getRowNum)
                        .orderByAsc(Seat::getColNum));
        if (seats.isEmpty()) {
            return Collections.emptyList();
        }
        return seats.stream().map(seat -> {
            SeatVO vo = new SeatVO();
            BeanUtils.copyProperties(seat, vo);
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public SeatVO getSeatById(Long seatId) {
        Seat seat = seatMapper.selectById(seatId);
        if (seat == null) {
            throw new BizException("座位不存在");
        }
        SeatVO vo = new SeatVO();
        BeanUtils.copyProperties(seat, vo);
        return vo;
    }

    @Override
    public int lockSeats(List<Long> seatIds, int lockMinutes) {
        if (seatIds == null || seatIds.isEmpty()) {
            return 0;
        }
        LocalDateTime expireTime = LocalDateTime.now().plusMinutes(lockMinutes);
        int locked = seatMapper.batchLockSeats(seatIds, expireTime);
        log.info("座位锁定请求: 请求{}个, 实际锁定{}个, 过期时间={}分钟后", seatIds.size(), locked, lockMinutes);
        return locked;
    }

    @Override
    public void markSeatSold(Long seatId) {
        Seat seat = seatMapper.selectById(seatId);
        if (seat == null) {
            throw new BizException("座位不存在");
        }
        if (seat.getStatus() != 1) {
            throw new BizException("座位状态异常，无法标记已售（当前状态: " + seat.getStatus() + "）");
        }
        seat.setStatus(2); // 已售（从锁定→已售）
        seat.setLockExpireTime(null); // 清除锁定时间
        seatMapper.updateById(seat);
        log.info("座位标记已售: seatId={}, row={}, col={}", seatId, seat.getRowNum(), seat.getColNum());
    }

    @Override
    public void releaseSeat(Long seatId) {
        Seat seat = seatMapper.selectById(seatId);
        if (seat == null) {
            log.warn("座位不存在，跳过释放: seatId={}", seatId);
            return;
        }
        if (seat.getStatus() != 1 && seat.getStatus() != 2) {
            log.warn("座位不是锁定或已售状态，跳过释放: seatId={}, status={}", seatId, seat.getStatus());
            return;
        }
        seat.setStatus(0); // 可选（从锁定/已售→可选）
        seat.setLockExpireTime(null);
        seatMapper.updateById(seat);
        log.info("座位释放: seatId={}, row={}, col={}", seatId, seat.getRowNum(), seat.getColNum());
    }

    @Override
    @Scheduled(fixedRate = 30000) // 每30秒扫描一次
    public int releaseExpiredSeats() {
        LambdaQueryWrapper<Seat> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Seat::getStatus, 1) // 锁定中
               .lt(Seat::getLockExpireTime, LocalDateTime.now()); // 已过期
        List<Seat> expiredSeats = seatMapper.selectList(wrapper);
        if (expiredSeats.isEmpty()) {
            return 0;
        }
        for (Seat seat : expiredSeats) {
            seat.setStatus(0); // 恢复可选
            seat.setLockExpireTime(null);
            seatMapper.updateById(seat);
        }
        log.info("自动释放过期座位: {}个", expiredSeats.size());
        return expiredSeats.size();
    }

    /** 统计某票档的可选座位数（= 可用库存） */
    private int countAvailableStock(Long ticketLevelId) {
        Long count = seatMapper.selectCount(
                new LambdaQueryWrapper<Seat>()
                        .eq(Seat::getTicketLevelId, ticketLevelId)
                        .eq(Seat::getStatus, 0));
        return count != null ? count.intValue() : 0;
    }

    @Override
    public List<Long> getOffShelfEventIds() {
        // 已下架活动ID查询（保留接口供外部使用）
        List<Event> events = eventMapper.selectList(
                new LambdaQueryWrapper<Event>().eq(Event::getStatus, 2));
        return events.stream().map(Event::getId).collect(Collectors.toList());
    }
}
