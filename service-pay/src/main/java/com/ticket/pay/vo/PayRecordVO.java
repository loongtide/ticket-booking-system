package com.ticket.pay.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付记录VO
 */
@Data
public class PayRecordVO {
    private Long id;
    private String payNo;
    private String orderNo;
    private BigDecimal amount;
    private Integer payChannel;
    private Integer status;
    private LocalDateTime payTime;
    private LocalDateTime createTime;
}
