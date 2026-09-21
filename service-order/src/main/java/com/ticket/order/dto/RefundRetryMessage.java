package com.ticket.order.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 退款重试 MQ 消息体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RefundRetryMessage {
    private Long refundRecordId;
    private String orderNo;
    private int retryCount;
}
