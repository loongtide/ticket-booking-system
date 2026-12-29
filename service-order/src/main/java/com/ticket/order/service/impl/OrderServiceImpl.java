package com.ticket.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ticket.common.constant.RedisConstant;
import com.ticket.common.exception.BizException;
import com.ticket.common.result.R;
import com.ticket.common.vo.TicketLevelVO;
import com.ticket.order.dto.CreateOrderDTO;
import com.ticket.order.dto.OrderItemDTO;
import com.ticket.order.dto.RefundProcessMessage;
import com.ticket.order.dto.RefundRetryMessage;
import com.ticket.order.entity.Order;
import com.ticket.order.entity.OrderItem;
import com.ticket.order.entity.RefundRecord;
import com.ticket.order.feign.EventFeignClient;
import com.ticket.order.feign.PayFeignClient;
import com.ticket.order.mapper.OrderItemMapper;
import com.ticket.order.mapper.OrderMapper;
import com.ticket.order.mapper.RefundRecordMapper;
import com.ticket.order.service.OrderCreateService;
import com.ticket.order.service.OrderService;
import com.ticket.order.vo.OrderDetailVO;
import com.ticket.order.vo.OrderItemVO;
import com.ticket.order.vo.OrderListVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final RefundRecordMapper refundRecordMapper;
    private final EventFeignClient eventFeignClient;
    private final PayFeignClient payFeignClient;
    private final StringRedisTemplate redisTemplate;
    private final OrderCreateService orderCreateService;
    private final RocketMQTemplate rocketMQTemplate;

    @Override
    public Long createOrder(Long userId, CreateOrderDTO dto) {
        // ====== 第0步：幂等校验（基于 requestId） ======
        String requestId = dto.getRequestId();
        if (requestId == null || requestId.isEmpty()) {
            throw new BizException("缺少请求ID");
        }
        String idempotentKey = RedisConstant.ORDER_IDEMPOTENT_PREFIX + requestId;
        Boolean isNew = redisTemplate.opsForValue().setIfAbsent(idempotentKey, "1", 60, TimeUnit.SECONDS);
        if (Boolean.FALSE.equals(isNew)) {
            throw new BizException("请勿重复提交");
        }

        // ====== 第1步：事务外 Feign 锁定座位（乐观锁防超卖） ======
        List<Long> seatIds = dto.getItems().stream()
                .map(OrderItemDTO::getSeatId)
                .collect(Collectors.toList());
        if (seatIds.isEmpty()) {
            throw new BizException("请选择座位");
        }
        R<Integer> lockResult = eventFeignClient.lockSeats(seatIds, 15);
        if (lockResult == null || lockResult.getCode() != 200) {
            String msg = lockResult != null ? lockResult.getMessage() : "服务调用失败";
            throw new BizException("座位锁定失败：" + msg);
        }

        // ====== 第2步：事务外 Feign 获取票档价格 ======
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();
        try {
            for (OrderItemDTO item : dto.getItems()) {
                R<TicketLevelVO> ticketResult = eventFeignClient.getTicketLevelInfo(item.getTicketLevelId());
                if (ticketResult == null || ticketResult.getData() == null) {
                    throw new BizException("票档信息获取失败");
                }
                BigDecimal price = ticketResult.getData().getPrice();
                totalAmount = totalAmount.add(price);

                OrderItem orderItem = new OrderItem();
                orderItem.setTicketLevelId(item.getTicketLevelId());
                orderItem.setSeatId(item.getSeatId());
                orderItem.setViewerName(item.getViewerName());
                orderItem.setViewerIdNumber(item.getViewerIdNumber());
                orderItem.setPrice(price);
                orderItem.setTicketCode(generateTicketCode());
                orderItem.setVerifyStatus(0);
                orderItems.add(orderItem);
            }

            // ====== 第3步：本地事务创建订单（短事务，无 Feign 调用） ======
            return orderCreateService.createOrder(userId, dto, totalAmount, orderItems);
        } catch (Exception e) {
            // 订单创建失败，释放已锁定的座位
            log.error("订单创建失败，释放锁定座位", e);
            for (Long seatId : seatIds) {
                try { eventFeignClient.releaseSeat(seatId); } catch (Exception ex) { log.warn("释放座位失败: {}", seatId); }
            }
            throw e;
        }
    }

    @Override
    public List<OrderListVO> listMyOrders(Long userId, Integer status) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Order::getUserId, userId);
        if (status != null) {
            wrapper.eq(Order::getStatus, status);
        }
        wrapper.orderByDesc(Order::getCreateTime);

        List<Order> orders = orderMapper.selectList(wrapper);
        return orders.stream().map(order -> {
            OrderListVO vo = new OrderListVO();
            vo.setId(order.getId());
            vo.setOrderNo(order.getOrderNo());
            vo.setEventId(order.getEventId());
            vo.setEventTitle(fetchEventTitle(order.getEventId()));
            vo.setTotalAmount(order.getTotalAmount());
            vo.setStatus(order.getStatus());
            vo.setPayTime(order.getPayTime());
            vo.setExpireTime(order.getExpireTime());
            vo.setCreateTime(order.getCreateTime());
            return vo;
        }).collect(Collectors.toList());
    }

    /** 订单列表展示用：查活动标题，活动服务不可用时降级为「活动<id>」 */
    private String fetchEventTitle(Long eventId) {
        try {
            R<?> eventResult = eventFeignClient.getEventDetail(eventId);
            if (eventResult != null && eventResult.getData() != null) {
                @SuppressWarnings("unchecked")
                Map<String, Object> eventData = (Map<String, Object>) eventResult.getData();
                String title = (String) eventData.get("title");
                if (title != null) {
                    return title;
                }
            }
        } catch (Exception e) {
            log.warn("获取活动标题失败: eventId={}", eventId);
        }
        return "活动" + eventId;
    }

    @Override
    public OrderDetailVO getOrderDetail(Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException("订单不存在");
        }

        OrderDetailVO detail = new OrderDetailVO();
        detail.setId(order.getId());
        detail.setOrderNo(order.getOrderNo());
        detail.setUserId(order.getUserId());
        detail.setEventId(order.getEventId());
        detail.setSessionId(order.getSessionId());
        detail.setTotalAmount(order.getTotalAmount());
        detail.setStatus(order.getStatus());
        detail.setPayTime(order.getPayTime());
        detail.setExpireTime(order.getExpireTime());
        detail.setCreateTime(order.getCreateTime());

        // Feign获取活动详情（含场次信息）
        try {
            R<?> eventResult = eventFeignClient.getEventDetail(order.getEventId());
            if (eventResult != null && eventResult.getData() != null) {
                @SuppressWarnings("unchecked")
                Map<String, Object> eventData = (Map<String, Object>) eventResult.getData();
                detail.setEventTitle((String) eventData.get("title"));
                detail.setVenueName((String) eventData.get("venueName"));
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> sessionsList = (List<Map<String, Object>>) eventData.get("sessions");
                if (sessionsList != null) {
                    for (Map<String, Object> s : sessionsList) {
                        Long sid = ((Number) s.get("id")).longValue();
                        if (sid.equals(order.getSessionId())) {
                            detail.setSessionName((String) s.get("sessionName"));
                            String showTime = (String) s.get("showTime");
                            if (showTime != null) {
                                detail.setSessionStartTime(LocalDateTime.parse(showTime.replace(" ", "T")));
                            }
                            break;
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("获取活动详情失败: eventId={}", order.getEventId(), e);
            detail.setEventTitle("活动" + order.getEventId());
        }

        // 查订单明细
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));
        detail.setItems(items.stream().map(item -> {
            OrderItemVO ivo = new OrderItemVO();
            ivo.setId(item.getId());
            ivo.setTicketLevelId(item.getTicketLevelId());
            ivo.setSeatId(item.getSeatId());
            ivo.setViewerName(item.getViewerName());
            ivo.setViewerIdNumber(item.getViewerIdNumber());
            ivo.setPrice(item.getPrice());
            ivo.setQuantity(1);
            ivo.setTicketCode(item.getTicketCode());
            ivo.setVerifyStatus(item.getVerifyStatus());
            if (item.getSeatId() != null) {
                try {
                    R<?> seatResult = eventFeignClient.getSeatById(item.getSeatId());
                    if (seatResult != null && seatResult.getData() != null) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> seatData = (Map<String, Object>) seatResult.getData();
                        ivo.setRowNum((String) seatData.get("rowNum"));
                        ivo.setColNum((String) seatData.get("colNum"));
                    }
                } catch (Exception e) {
                    log.warn("获取座位信息失败: seatId={}", item.getSeatId());
                }
            }
            try {
                R<TicketLevelVO> ticketResult = eventFeignClient.getTicketLevelInfo(item.getTicketLevelId());
                if (ticketResult != null && ticketResult.getData() != null) {
                    ivo.setLevelName(ticketResult.getData().getLevelName());
                }
            } catch (Exception e) {
                log.warn("获取票档信息失败: ticketLevelId={}", item.getTicketLevelId());
                ivo.setLevelName("票档" + item.getTicketLevelId());
            }
            return ivo;
        }).collect(Collectors.toList()));

        return detail;
    }

    @Override
    @Transactional
    public void fakePay(Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException("订单不存在");
        }
        if (order.getStatus() != 0) {
            throw new BizException("订单状态异常，无法支付");
        }
        if (order.getExpireTime() != null && LocalDateTime.now().isAfter(order.getExpireTime())) {
            order.setStatus(4); // 已取消
            orderMapper.updateById(order);
            throw new BizException("订单已过期，请重新下单");
        }
        order.setStatus(1); // 已支付
        order.setPayTime(LocalDateTime.now());
        orderMapper.updateById(order);

        // 发送 MQ 消息通知标记座位已售（事务外异步处理）
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));
        for (OrderItem item : items) {
            if (item.getSeatId() != null) {
                try {
                    eventFeignClient.markSeatSold(item.getSeatId());
                } catch (Exception e) {
                    log.error("标记座位已售失败，需重试: seatId={}", item.getSeatId(), e);
                }
            }
        }
        log.info("模拟支付成功: orderId={}, orderNo={}", orderId, order.getOrderNo());
    }

    // ==================== 用户取消订单 ====================

    @Override
    public void cancelOrder(Long userId, Long orderId) {
        // ====== 第1步：校验 ======
        Order order = orderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException("订单不存在");
        }
        if (order.getStatus() != 0) {
            throw new BizException("只能取消待支付的订单");
        }

        // ====== 第2步：条件更新订单状态（乐观锁防并发） ======
        // UPDATE t_order SET status=4 WHERE id=? AND status=0
        int rows = orderMapper.update(null,
                new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Order>()
                        .eq(Order::getId, orderId)
                        .eq(Order::getStatus, 0)
                        .set(Order::getStatus, 4));
        if (rows == 0) {
            throw new BizException("订单状态已变更，请刷新后重试");
        }

        // ====== 第3步：本地DB更新后，释放座位（Feign远程调用，不在事务内） ======
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));
        for (OrderItem item : items) {
            if (item.getSeatId() != null) {
                try {
                    eventFeignClient.releaseSeat(item.getSeatId());
                } catch (Exception e) {
                    log.warn("取消订单释放座位失败: seatId={}", item.getSeatId());
                }
            }
        }
        log.info("订单取消：orderNo={}", order.getOrderNo());
    }

    @Override
    @Transactional
    public void payCallback(String orderNo) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BizException("订单不存在");
        }
        if (order.getStatus() != 0) {
            log.warn("订单状态不是待支付，跳过回调：orderNo={}, status={}", orderNo, order.getStatus());
            return;
        }
        order.setStatus(1); // 已支付
        order.setPayTime(LocalDateTime.now());
        orderMapper.updateById(order);

        log.info("订单支付成功：orderNo={}", orderNo);
    }

    // ==================== 用户退票（核心改造） ====================

    @Override
    public void refundOrder(Long userId, Long orderId, String reason) {
        // ====== 第1步：校验（无事务） ======
        Order order = orderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException("订单不存在");
        }
        if (order.getStatus() != 1) {
            throw new BizException("只能退已支付的订单");
        }

        // ====== 第2步：条件更新订单状态（乐观锁防并发） ======
        // UPDATE t_order SET status=3 WHERE id=? AND status=1
        // 只有 status=1 时才能更新成功，防止并发退票
        int rows = orderMapper.update(null,
                new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Order>()
                        .eq(Order::getId, orderId)
                        .eq(Order::getStatus, 1)
                        .set(Order::getStatus, 3));
        if (rows == 0) {
            throw new BizException("订单状态已变更，请刷新后重试");
        }

        // ====== 第3步：本地DB更新后，发送 MQ 消息异步处理（事务外） ======
        // 由 RefundProcessConsumer 负责：释放座位 + 调用支付退款
        // 延迟10秒执行，确保本地DB已提交
        try {
            rocketMQTemplate.syncSend("ORDER_REFUND_PROCESS",
                    MessageBuilder.withPayload(new RefundProcessMessage(orderId, order.getOrderNo(), reason)).build(),
                    3000, 3);
            log.info("退票消息已发送: orderNo={}, reason={}", order.getOrderNo(), reason);
        } catch (Exception e) {
            // MQ发送失败，订单已是已退票状态，需人工补偿
            log.error("退票MQ消息发送失败，需人工补偿: orderNo={}", order.getOrderNo(), e);
        }
    }

    // ==================== 活动下架相关 ====================

    @Override
    public int adminCancelPendingOrders(Long eventId) {
        // ====== 第1步：查询待支付订单 ======
        List<Order> pendingOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getEventId, eventId)
                        .eq(Order::getStatus, 0));

        if (pendingOrders.isEmpty()) {
            return 0;
        }

        // ====== 第2步：条件更新订单状态 + 收集座位释放任务 ======
        List<Long> seatIdsToRelease = new ArrayList<>();
        int count = 0;
        for (Order order : pendingOrders) {
            // 条件更新：WHERE id=? AND status=0 → status=4
            int rows = orderMapper.update(null,
                    new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Order>()
                            .eq(Order::getId, order.getId())
                            .eq(Order::getStatus, 0)
                            .set(Order::getStatus, 4));
            if (rows > 0) {
                List<OrderItem> items = orderItemMapper.selectList(
                        new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));
                for (OrderItem item : items) {
                    if (item.getSeatId() != null) {
                        seatIdsToRelease.add(item.getSeatId());
                    }
                }
                count++;
            }
        }

        // ====== 第3步：本地DB更新后，释放座位（Feign远程调用，不在事务内） ======
        for (Long seatId : seatIdsToRelease) {
            try {
                eventFeignClient.releaseSeat(seatId);
            } catch (Exception e) {
                log.warn("关闭待支付订单释放座位失败: seatId={}", seatId);
            }
        }

        log.info("活动下架关闭待支付订单: eventId={}, 处理{}个", eventId, count);
        return count;
    }

    @Override
    public int adminMarkOrdersPendingRefund(Long eventId, String reason) {
        // ====== 第1步：查询已支付订单 ======
        List<Order> paidOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getEventId, eventId)
                        .eq(Order::getStatus, 1)
                        .eq(Order::getRefundStatus, 0));

        if (paidOrders.isEmpty()) {
            return 0;
        }

        // ====== 第2步：条件更新 + 生成退款记录 + 收集座位释放任务 ======
        List<Long> seatIdsToRelease = new ArrayList<>();
        int count = 0;
        for (Order order : paidOrders) {
            // 条件更新：WHERE id=? AND status=1 AND refundStatus=0 → refundStatus=1
            int rows = orderMapper.update(null,
                    new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Order>()
                            .eq(Order::getId, order.getId())
                            .eq(Order::getStatus, 1)
                            .eq(Order::getRefundStatus, 0)
                            .set(Order::getRefundStatus, 1));
            if (rows == 0) {
                continue; // 已被其他线程处理
            }

            // 收集需要释放的座位ID
            List<OrderItem> items = orderItemMapper.selectList(
                    new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));
            for (OrderItem item : items) {
                if (item.getSeatId() != null) {
                    seatIdsToRelease.add(item.getSeatId());
                }
            }

            // 生成退款记录
            RefundRecord record = new RefundRecord();
            record.setOrderId(order.getId());
            record.setOrderNo(order.getOrderNo());
            record.setRefundAmount(order.getTotalAmount());
            record.setReason(reason);
            record.setStatus(0);
            record.setRetryCount(0);
            refundRecordMapper.insert(record);

            // 发送 MQ 延迟消息触发首次退款尝试
            try {
                rocketMQTemplate.syncSend("REFUND_RETRY",
                        MessageBuilder.withPayload(new RefundRetryMessage(record.getId(), record.getOrderNo(), 0)).build(), 3000, 3);
            } catch (Exception e) {
                log.error("发送退款重试MQ消息失败，退款记录已保存，可后续补偿: orderNo={}", record.getOrderNo(), e);
            }

            count++;
        }

        // ====== 第3步：本地DB更新后，释放座位（Feign远程调用，不在事务内） ======
        for (Long seatId : seatIdsToRelease) {
            try {
                eventFeignClient.releaseSeat(seatId);
                log.info("标记待退款释放座位成功: seatId={}", seatId);
            } catch (Exception e) {
                log.warn("标记待退款释放座位失败: seatId={}", seatId);
            }
        }

        log.info("活动下架标记待退款订单: eventId={}, 处理{}个", eventId, count);
        return count;
    }

    @Override
    public int handleTicketLevelDelete(Long ticketLevelId, String reason) {
        // ====== 第1步：查找含该票档的所有订单项 ======
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getTicketLevelId, ticketLevelId));
        if (items.isEmpty()) {
            return 0;
        }

        // ====== 第2步：收集不重复的订单ID ======
        List<Long> orderIds = items.stream().map(OrderItem::getOrderId).distinct().collect(Collectors.toList());
        List<Order> orders = orderMapper.selectBatchIds(orderIds);

        // ====== 第3步：条件更新 + 收集座位释放任务 ======
        List<Long> seatIdsToRelease = new ArrayList<>();
        int count = 0;
        for (Order order : orders) {
            if (order.getStatus() == 3 || order.getStatus() == 4) {
                continue;
            }

            if (order.getStatus() == 0) {
                // 待支付：条件更新取消订单
                int rows = orderMapper.update(null,
                        new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Order>()
                                .eq(Order::getId, order.getId())
                                .eq(Order::getStatus, 0)
                                .set(Order::getStatus, 4));
                if (rows > 0) {
                    List<OrderItem> orderItems = orderItemMapper.selectList(
                            new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));
                    for (OrderItem item : orderItems) {
                        if (item.getSeatId() != null) {
                            seatIdsToRelease.add(item.getSeatId());
                        }
                    }
                    count++;
                }
            } else if (order.getStatus() == 1 && (order.getRefundStatus() == null || order.getRefundStatus() == 0)) {
                // 已支付且未退款：条件更新标记待退款
                int rows = orderMapper.update(null,
                        new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Order>()
                                .eq(Order::getId, order.getId())
                                .eq(Order::getStatus, 1)
                                .set(Order::getRefundStatus, 1));
                if (rows > 0) {
                    List<OrderItem> orderItems = orderItemMapper.selectList(
                            new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));
                    for (OrderItem item : orderItems) {
                        if (item.getSeatId() != null) {
                            seatIdsToRelease.add(item.getSeatId());
                        }
                    }

                    RefundRecord record = new RefundRecord();
                    record.setOrderId(order.getId());
                    record.setOrderNo(order.getOrderNo());
                    record.setRefundAmount(order.getTotalAmount());
                    record.setReason(reason);
                    record.setStatus(0);
                    record.setRetryCount(0);
                    refundRecordMapper.insert(record);

                    try {
                        rocketMQTemplate.syncSend("REFUND_RETRY",
                                MessageBuilder.withPayload(new RefundRetryMessage(record.getId(), record.getOrderNo(), 0)).build(), 3000, 3);
                    } catch (Exception e) {
                        log.error("发送退款重试MQ消息失败: orderNo={}", record.getOrderNo(), e);
                    }
                    count++;
                }
            }
        }

        // ====== 第4步：本地DB更新后，释放座位（Feign远程调用，不在事务内） ======
        for (Long seatId : seatIdsToRelease) {
            try {
                eventFeignClient.releaseSeat(seatId);
                log.info("删除票档释放座位成功: seatId={}", seatId);
            } catch (Exception e) {
                log.warn("删除票档释放座位失败: seatId={}", seatId);
            }
        }

        log.info("删除票档处理订单: ticketLevelId={}, 处理{}个", ticketLevelId, count);
        return count;
    }

    // ==================== 工具方法 ====================

    private String generateTicketCode() {
        return "TK" + System.currentTimeMillis() + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }
}
