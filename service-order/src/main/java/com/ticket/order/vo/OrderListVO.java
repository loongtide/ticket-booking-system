package com.ticket.order.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单列表展示VO
 */
@Data
public class OrderListVO {
    private Long id;
    private String orderNo;
    private Long eventId;
    private String eventTitle;
    private BigDecimal totalAmount;
    private Integer status;
    private LocalDateTime payTime;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
}
