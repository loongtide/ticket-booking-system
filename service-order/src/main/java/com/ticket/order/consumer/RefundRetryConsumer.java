package com.ticket.order.consumer;

import com.ticket.common.result.R;
import com.ticket.order.dto.RefundRetryMessage;
import com.ticket.order.entity.Order;
import com.ticket.order.entity.RefundRecord;
import com.ticket.order.feign.PayFeignClient;
import com.ticket.order.mapper.OrderMapper;
import com.ticket.order.mapper.RefundRecordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

/**
 * 退款重试消费者
 * 退款失败后发送延迟消息，按递增延迟重试，最多5次
 * 延迟级别：1=1s 2=5s 3=10s 4=30s 5=1m 6=2m 7=3m 8=4m ...
 */
@Component
@Slf4j
@RequiredArgsConstructor
@RocketMQMessageListener(
        topic = "REFUND_RETRY",
        consumerGroup = "order-refund-retry-group"
)
public class RefundRetryConsumer implements RocketMQListener<RefundRetryMessage> {

    private static final int MAX_RETRY = 5;
    /** 递增延迟级别：10s, 30s, 1m, 2m, 3m */
    private static final int[] DELAY_LEVELS = {3, 4, 5, 6, 7};

    private final RefundRecordMapper refundRecordMapper;
    private final OrderMapper orderMapper;
    private final PayFeignClient payFeignClient;
    private final RocketMQTemplate rocketMQTemplate;

    @Override
    public void onMessage(RefundRetryMessage msg) {
        RefundRecord record = refundRecordMapper.selectById(msg.getRefundRecordId());
        if (record == null) {
            log.warn("退款重试：记录不存在, refundRecordId={}", msg.getRefundRecordId());
            return;
        }
        // 已完成（成功或超过重试上限）则跳过
        if (record.getStatus() == 2 || record.getRetryCount() >= MAX_RETRY) {
            return;
        }

        try {
            // 标记为处理中
            record.setStatus(1); // 处理中
            record.setRetryCount(record.getRetryCount() + 1);
            refundRecordMapper.updateById(record);

            // 调用支付服务退款（Feign 降级会返回 code=500 的 R，需校验业务码）
            R<Void> refundResult = payFeignClient.refund(record.getOrderNo(), record.getRefundAmount(), record.getReason());
            if (refundResult == null || refundResult.getCode() == null || refundResult.getCode() != 200) {
                throw new RuntimeException("支付服务退款失败: "
                        + (refundResult != null ? refundResult.getMessage() : "无响应"));
            }

            // 退款成功
            record.setStatus(2); // 成功
            record.setErrorMsg(null);
            refundRecordMapper.updateById(record);

            // 更新订单退款状态
            Order order = orderMapper.selectById(record.getOrderId());
            if (order != null) {
                order.setRefundStatus(3); // 退款成功
                order.setStatus(3); // 已退票
                orderMapper.updateById(order);
            }
            log.info("退款成功: orderNo={}, retryCount={}", record.getOrderNo(), record.getRetryCount());
        } catch (Exception e) {
            String errorMsg = e.getMessage() != null ? e.getMessage().substring(0, Math.min(500, e.getMessage().length())) : "未知错误";
            record.setStatus(3); // 失败
            record.setErrorMsg(errorMsg);
            refundRecordMapper.updateById(record);
            log.error("退款失败: orderNo={}, retryCount={}, error={}", record.getOrderNo(), record.getRetryCount(), errorMsg);

            // 未超过最大重试次数，发送延迟消息重试
            if (record.getRetryCount() < MAX_RETRY) {
                int delayLevel = DELAY_LEVELS[Math.min(record.getRetryCount() - 1, DELAY_LEVELS.length - 1)];
                RefundRetryMessage retryMsg = new RefundRetryMessage(
                        record.getId(), record.getOrderNo(), record.getRetryCount());
                sendDelayMessage(retryMsg, delayLevel);
                log.info("发送退款重试延迟消息: orderNo={}, retryCount={}, delayLevel={}",
                        record.getOrderNo(), record.getRetryCount(), delayLevel);
            } else {
                log.error("退款达到最大重试次数: orderNo={}, refundRecordId={}", record.getOrderNo(), record.getId());
            }
        }
        // 注意：座位释放已在 adminMarkOrdersPendingRefund / handleTicketLevelDelete 中立即执行
        // 这里不再重复释放，避免重复调用
    }

    /**
     * 发送延迟消息（使用 RocketMQTemplate.syncSend 的 delayLevel 重载）
     * @param msg 退款重试消息
     * @param delayLevel RocketMQ 延迟级别
     */
    private void sendDelayMessage(RefundRetryMessage msg, int delayLevel) {
        try {
            // syncSend 的 delayLevel 重载要求 Message<?> 类型，需用 MessageBuilder 包装
            rocketMQTemplate.syncSend("REFUND_RETRY",
                    MessageBuilder.withPayload(msg).build(), 3000, delayLevel);
        } catch (Exception e) {
            log.error("发送退款重试延迟消息失败: orderNo={}", msg.getOrderNo(), e);
        }
    }
}
