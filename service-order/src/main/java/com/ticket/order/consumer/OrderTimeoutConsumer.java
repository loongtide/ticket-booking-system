package com.ticket.order.consumer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ticket.order.entity.Order;
import com.ticket.order.entity.OrderItem;
import com.ticket.order.feign.EventFeignClient;
import com.ticket.order.mapper.OrderItemMapper;
import com.ticket.order.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单超时取消消费者
 * 下单时发送延迟消息（15分钟），到期后检查订单是否仍为待支付，若是则自动取消
 */
@Component
@Slf4j
@RequiredArgsConstructor
@RocketMQMessageListener(
        topic = "ORDER_TIMEOUT_CANCEL",
        consumerGroup = "order-timeout-cancel-group"
)
public class OrderTimeoutConsumer implements RocketMQListener<Long> {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final EventFeignClient eventFeignClient;

    @Override
    public void onMessage(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            log.warn("订单超时检查：订单不存在, orderId={}", orderId);
            return;
        }
        // 只处理待支付订单
        if (order.getStatus() != 0) {
            log.debug("订单超时检查：订单已非待支付状态, orderNo={}, status={}", order.getOrderNo(), order.getStatus());
            return;
        }
        // 双重检查过期时间
        if (order.getExpireTime() != null && LocalDateTime.now().isBefore(order.getExpireTime())) {
            log.debug("订单超时检查：订单尚未过期, orderNo={}", order.getOrderNo());
            return;
        }

        try {
            // 释放座位
            List<OrderItem> items = orderItemMapper.selectList(
                    new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));
            for (OrderItem item : items) {
                if (item.getSeatId() != null) {
                    try {
                        eventFeignClient.releaseSeat(item.getSeatId());
                    } catch (Exception e) {
                        log.warn("订单超时取消释放座位失败: seatId={}", item.getSeatId());
                    }
                }
            }
            // 更新订单状态
            order.setStatus(4); // 已取消
            orderMapper.updateById(order);
            log.info("订单超时自动取消: orderNo={}", order.getOrderNo());
        } catch (Exception e) {
            log.error("订单超时取消处理失败: orderNo={}", order.getOrderNo(), e);
            throw e; // 抛出异常让 MQ 重试
        }
    }
}
