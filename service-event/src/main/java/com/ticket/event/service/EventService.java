package com.ticket.event.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ticket.common.vo.SeatVO;
import com.ticket.common.vo.TicketLevelVO;
import com.ticket.event.dto.EventCreateDTO;
import com.ticket.event.dto.SeatGenerateDTO;
import com.ticket.event.dto.SessionCreateDTO;
import com.ticket.event.dto.TicketLevelCreateDTO;
import com.ticket.event.vo.*;

import java.util.List;

public interface EventService {

    /** 活动列表（分页 + 筛选） */
    Page<EventListVO> listEvents(Integer page, Integer size, Integer category, String city, String keyword);

    /** 活动详情（含场次 + 票档） */
    EventDetailVO getEventDetail(Long eventId);

    /** 创建活动 */
    Long createEvent(EventCreateDTO dto);

    /** 上架活动 */
    void onShelf(Long eventId);

    /** 下架活动 */
    void offShelf(Long eventId);

    /** 添加场次 */
    Long addSession(SessionCreateDTO dto);

    /** 获取场次详情（含票档） */
    SessionDetailVO getSessionDetail(Long sessionId);

    /** 添加票档 */
    Long addTicketLevel(TicketLevelCreateDTO dto);

    /** 获取固定座位区域列表 */
    List<String> getSeatAreas();

    /** 查询座位图 */
    List<SeatVO> getSeatMap(Long sessionId, Long ticketLevelId);

    /** 获取票档信息（Feign调用） */
    TicketLevelVO getTicketLevelInfo(Long ticketLevelId);

    // ==================== 管理端接口 ====================

    /** 管理端：活动列表（所有状态 + 模糊搜索） */
    Page<EventListVO> adminListEvents(Integer page, Integer size, String keyword, Integer status);

    /** 管理端：修改活动 */
    void updateEvent(Long id, EventCreateDTO dto);

    /** 管理端：删除活动 */
    void deleteEvent(Long id);

    /** 管理端：删除场次 */
    void deleteSession(Long sessionId);

    /** 管理端：删除票档 */
    void deleteTicketLevel(Long levelId);

    // ==================== 座位接口 ====================

    /** 生成座位（管理员操作） */
    void generateSeats(SeatGenerateDTO dto);

    /** 查询某票档的座位图 */
    List<SeatVO> getSeatsByLevel(Long ticketLevelId);

    /** 查询单个座位 */
    SeatVO getSeatById(Long seatId);

    /** 批量锁定座位（乐观锁，0→1，返回锁定成功数） */
    int lockSeats(List<Long> seatIds, int lockMinutes);

    /** 标记座位已售（支付回调，1→2） */
    void markSeatSold(Long seatId);

    /** 释放座位（恢复为可选，1→0） */
    void releaseSeat(Long seatId);

    /** 自动释放过期锁定座位（定时任务调用） */
    int releaseExpiredSeats();

    /** 获取所有已下架活动ID（供补偿定时任务调用） */
    List<Long> getOffShelfEventIds();
}
