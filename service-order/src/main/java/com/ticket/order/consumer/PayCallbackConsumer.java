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
 * 支付回调消费者
 * Pay 服务支付成功后发送 MQ 消息，Order 服务消费后更新订单状态 + 标记座位已售
 */
@Component
@Slf4j
@RequiredArgsConstructor
@RocketMQMessageListener(
        topic = "PAY_CALLBACK",
        consumerGroup = "order-pay-callback-group"
)
public class PayCallbackConsumer implements RocketMQListener<String> {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final EventFeignClient eventFeignClient;

    @Override
    public void onMessage(String orderNo) {
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            log.warn("支付回调：订单不存在, orderNo={}", orderNo);
            return;
        }
        // 幂等：只处理待支付订单
        if (order.getStatus() != 0) {
            log.warn("支付回调：订单状态不是待支付，跳过, orderNo={}, status={}", orderNo, order.getStatus());
            return;
        }

        try {
            // 更新订单为已支付
            order.setStatus(1);
            order.setPayTime(LocalDateTime.now());
            orderMapper.updateById(order);

            // 标记座位已售（事务外，失败不影响订单状态）
            List<OrderItem> items = orderItemMapper.selectList(
                    new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, order.getId()));
            for (OrderItem item : items) {
                if (item.getSeatId() != null) {
                    try {
                        eventFeignClient.markSeatSold(item.getSeatId());
                    } catch (Exception e) {
                        log.error("支付回调标记座位已售失败: seatId={}", item.getSeatId(), e);
                    }
                }
            }
            log.info("支付回调处理成功: orderNo={}", orderNo);
        } catch (Exception e) {
            log.error("支付回调处理失败: orderNo={}", orderNo, e);
            throw e; // 抛出异常让 MQ 重试
        }
    }
}
