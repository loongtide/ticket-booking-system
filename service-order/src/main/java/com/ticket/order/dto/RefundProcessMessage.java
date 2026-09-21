package com.ticket.order.dto;

import lombok.Data;

/**
 * 退票处理消息（含重试计数）
 */
@Data
public class RefundProcessMessage {

    private Long orderId;
    private String orderNo;
    private String reason;
    private int retryCount;

    public RefundProcessMessage() {
    }

    public RefundProcessMessage(Long orderId, String orderNo, String reason) {
        this.orderId = orderId;
        this.orderNo = orderNo;
        this.reason = reason;
        this.retryCount = 0;
    }

    public RefundProcessMessage(Long orderId, String orderNo, String reason, int retryCount) {
        this.orderId = orderId;
        this.orderNo = orderNo;
        this.reason = reason;
        this.retryCount = retryCount;
    }
}
