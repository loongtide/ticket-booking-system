package com.ticket.pay.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 发起支付入参
 */
@Data
public class PayDTO {
    private String orderNo;
    private BigDecimal amount;
    /** 1模拟支付宝 2模拟微信 */
    private Integer payChannel;
}
