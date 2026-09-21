package com.ticket.order.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单详情VO（含购票明细）
 */
@Data
public class OrderDetailVO {
    private Long id;
    private String orderNo;
    private Long userId;
    private Long eventId;
    private String eventTitle;
    private String venueName;
    private Long sessionId;
    private String sessionName;
    private LocalDateTime sessionStartTime;
    private BigDecimal totalAmount;
    private Integer status;
    private LocalDateTime payTime;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;

    /** 购票明细 */
    private List<OrderItemVO> items;
}
