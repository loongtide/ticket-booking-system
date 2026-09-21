package com.ticket.order.service.impl;

import com.ticket.order.dto.CreateOrderDTO;
import com.ticket.order.entity.Order;
import com.ticket.order.entity.OrderItem;
import com.ticket.order.mapper.OrderItemMapper;
import com.ticket.order.mapper.OrderMapper;
import com.ticket.order.service.OrderCreateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 订单创建服务实现
 * 独立 Service 保证 @Transactional 通过 Spring AOP 代理生效
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class OrderCreateServiceImpl implements OrderCreateService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final RocketMQTemplate rocketMQTemplate;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createOrder(Long userId, CreateOrderDTO dto, BigDecimal totalAmount, List<OrderItem> orderItems) {
        String orderNo = generateOrderNo();

        Order order = new Order();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setEventId(dto.getEventId());
        order.setSessionId(dto.getSessionId());
        order.setTotalAmount(totalAmount);
        order.setStatus(0); // 待支付
        order.setExpireTime(LocalDateTime.now().plusMinutes(15)); // 座位锁定15分钟，订单同步过期
        orderMapper.insert(order);

        for (OrderItem orderItem : orderItems) {
            orderItem.setOrderId(order.getId());
            orderItemMapper.insert(orderItem);
        }

        log.info("订单创建成功：orderNo={}, userId={}, amount={}, items={}", orderNo, userId, totalAmount, orderItems.size());

        // 发送延迟消息，15分钟后自动取消未支付订单（延迟级别15 = 15分钟）
        // 注意：只有 syncSend 支持 delayLevel，convertAndSend 不支持
        rocketMQTemplate.syncSend("ORDER_TIMEOUT_CANCEL",
                MessageBuilder.withPayload(order.getId()).build(), 3000, 15);
        log.info("发送订单超时取消延迟消息: orderNo={}, delayLevel=15(15min)", orderNo);

        return order.getId();
    }

    private String generateOrderNo() {
        return "TS" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + String.format("%06d", ThreadLocalRandom.current().nextInt(1000000));
    }
}
