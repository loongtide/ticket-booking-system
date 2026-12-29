package com.ticket.order.consumer;

import com.ticket.common.result.R;
import com.ticket.order.dto.RefundProcessMessage;
import com.ticket.order.entity.Order;
import com.ticket.order.entity.OrderItem;
import com.ticket.order.feign.EventFeignClient;
import com.ticket.order.feign.PayFeignClient;
import com.ticket.order.mapper.OrderItemMapper;
import com.ticket.order.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 退票处理消费者
 * 负责：释放座位 + 调用支付退款
 * 失败时发送延迟消息重试，最多5次
 * 延迟级别：3=10s, 4=30s, 5=1m, 6=2m, 7=3m
 */
@Component
@Slf4j
@RequiredArgsConstructor
@RocketMQMessageListener(
        topic = "ORDER_REFUND_PROCESS",
        consumerGroup = "order-refund-process-group"
)
public class RefundProcessConsumer implements RocketMQListener<RefundProcessMessage> {

    private static final int MAX_RETRY = 5;
    private static final int[] DELAY_LEVELS = {3, 4, 5, 6, 7};

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final EventFeignClient eventFeignClient;
    private final PayFeignClient payFeignClient;
    private final RocketMQTemplate rocketMQTemplate;

    @Override
    public void onMessage(RefundProcessMessage msg) {
        Order order = orderMapper.selectById(msg.getOrderId());
        if (order == null) {
            log.warn("退票处理：订单不存在, orderId={}", msg.getOrderId());
            return;
        }
        // 只有已退票状态（status=3）才处理
        if (order.getStatus() != 3) {
            log.warn("退票处理：订单状态不是已退票,跳过, orderId={}, status={}", msg.getOrderId(), order.getStatus());
            return;
        }
        // 退款已成功则不再处理
        if (order.getRefundStatus() != null && order.getRefundStatus() == 3) {
            log.info("退票处理：退款已成功,跳过, orderNo={}", msg.getOrderNo());
            return;
        }

        boolean allSuccess = true;

        // 1. 释放座位（幂等：releaseSeat 内部检查状态，已释放则跳过）
        List<OrderItem> items = orderItemMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, msg.getOrderId()));
        for (OrderItem item : items) {
            if (item.getSeatId() != null) {
                try {
                    R<?> releaseResult = eventFeignClient.releaseSeat(item.getSeatId());
                    if (releaseResult == null || releaseResult.getCode() == null || releaseResult.getCode() != 200) {
                        log.error("退票释放座位失败: seatId={}, message={}", item.getSeatId(),
                                releaseResult != null ? releaseResult.getMessage() : "无响应");
                        allSuccess = false;
                    } else {
                        log.info("退票释放座位成功: seatId={}", item.getSeatId());
                    }
                } catch (Exception e) {
                    log.error("退票释放座位失败: seatId={}", item.getSeatId(), e);
                    allSuccess = false;
                }
            }
        }

        // 2. 调用支付服务退款（Feign 降级会返回 code=500 的 R，不能只看是否抛异常）
        if (order.getRefundStatus() == null || order.getRefundStatus() != 3) {
            try {
                R<Void> refundResult = payFeignClient.refund(msg.getOrderNo(), order.getTotalAmount(), msg.getReason());
                if (refundResult == null || refundResult.getCode() == null || refundResult.getCode() != 200) {
                    throw new RuntimeException("支付服务退款失败: "
                            + (refundResult != null ? refundResult.getMessage() : "无响应"));
                }
                log.info("退票调用退款成功: orderNo={}", msg.getOrderNo());
                // 退款成功，更新订单退款状态
                order.setRefundStatus(3); // 退款成功
                orderMapper.updateById(order);
            } catch (Exception e) {
                log.error("退票调用退款失败: orderNo={}", msg.getOrderNo(), e);
                allSuccess = false;
            }
        }

        // 3. 全部成功则完成；否则重试
        if (allSuccess) {
            log.info("退票处理完成: orderNo={}, retryCount={}", msg.getOrderNo(), msg.getRetryCount());
        } else if (msg.getRetryCount() < MAX_RETRY) {
            int delayLevel = DELAY_LEVELS[Math.min(msg.getRetryCount(), DELAY_LEVELS.length - 1)];
            RefundProcessMessage retryMsg = new RefundProcessMessage(
                    msg.getOrderId(), msg.getOrderNo(), msg.getReason(), msg.getRetryCount() + 1);
            try {
                rocketMQTemplate.syncSend("ORDER_REFUND_PROCESS",
                        MessageBuilder.withPayload(retryMsg).build(), 3000, delayLevel);
                log.info("发送退票重试消息: orderNo={}, retryCount={}, delayLevel={}",
                        msg.getOrderNo(), msg.getRetryCount() + 1, delayLevel);
            } catch (Exception e) {
                log.error("发送退票重试消息失败: orderNo={}", msg.getOrderNo(), e);
            }
        } else {
            log.error("退票处理达到最大重试次数: orderNo={}, orderId={}", msg.getOrderNo(), msg.getOrderId());
            // 可在此处标记订单 refundStatus=4(退款失败)，供人工补偿
        }
    }
}
