package com.ticket.order.config;

import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.ticket.common.result.R;
import com.ticket.order.dto.CreateOrderDTO;
import lombok.extern.slf4j.Slf4j;

/**
 * Sentinel 限流/降级 统一处理类
 * 所有 blockHandler 方法必须是 public static，参数与原方法一致 + BlockException
 */
@Slf4j
public class SentinelBlockHandler {

    /** 创建订单 - 被限流 */
    public static R<Long> createOrderBlock(Long userId, CreateOrderDTO dto, BlockException ex) {
        log.warn("创建订单被限流: userId={}", userId);
        return R.error("系统繁忙，请稍后重试");
    }

    /** 订单列表 - 被限流 */
    public static R<?> listOrdersBlock(Long userId, Integer status, BlockException ex) {
        log.warn("查询订单列表被限流: userId={}", userId);
        return R.error("系统繁忙，请稍后重试");
    }

    /** 模拟支付 - 被限流 */
    public static R<Void> fakePayBlock(Long userId, Long orderId, BlockException ex) {
        log.warn("模拟支付被限流: userId={}, orderId={}", userId, orderId);
        return R.error("系统繁忙，请稍后重试");
    }

    /** 退票 - 被限流 */
    public static R<Void> refundOrderBlock(Long userId, Long orderId, String reason, BlockException ex) {
        log.warn("退票被限流: userId={}, orderId={}", userId, orderId);
        return R.error("系统繁忙，请稍后重试");
    }
}
