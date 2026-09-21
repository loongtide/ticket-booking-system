package com.ticket.order.consumer;

import com.ticket.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * 活动下架消费者
 * Event 服务下架活动后发送 MQ 消息，Order 服务消费后处理待支付订单和已支付订单
 */
@Component
@Slf4j
@RequiredArgsConstructor
@RocketMQMessageListener(
        topic = "EVENT_OFF_SHELF",
        consumerGroup = "order-event-offshelf-group"
)
public class EventOffShelfConsumer implements RocketMQListener<String> {

    private final OrderService orderService;

    /**
     * 消息格式：eventId|reason
     */
    @Override
    public void onMessage(String message) {
        try {
            String[] parts = message.split("\\|", 2);
            Long eventId = Long.parseLong(parts[0]);
            String reason = parts.length > 1 ? parts[1] : "活动下架自动退票";

            log.info("收到活动下架通知: eventId={}, reason={}", eventId, reason);

            // 1. 取消待支付订单 + 释放座位
            try {
                int cancelCount = orderService.adminCancelPendingOrders(eventId);
                log.info("活动下架关闭待支付订单: eventId={}, count={}", eventId, cancelCount);
            } catch (Exception e) {
                log.error("活动下架关闭待支付订单失败: eventId={}", eventId, e);
            }

            // 2. 标记已支付订单为待退款 + 生成退款记录 + 发送退款重试消息
            try {
                int refundCount = orderService.adminMarkOrdersPendingRefund(eventId, reason);
                log.info("活动下架标记待退款订单: eventId={}, count={}", eventId, refundCount);
            } catch (Exception e) {
                log.error("活动下架标记待退款订单失败: eventId={}", eventId, e);
            }
        } catch (Exception e) {
            log.error("活动下架通知处理失败: message={}", message, e);
            throw e; // 抛出异常让 MQ 重试
        }
    }
}
