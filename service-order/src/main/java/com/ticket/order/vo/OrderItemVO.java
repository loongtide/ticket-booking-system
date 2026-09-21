package com.ticket.order.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单明细项VO
 */
@Data
public class OrderItemVO {
    private Long id;
    private Long ticketLevelId;
    private String levelName;
    private Long seatId;
    private String rowNum;
    private String colNum;
    private String viewerName;
    private String viewerIdNumber;
    private BigDecimal price;
    private Integer quantity;
    private String ticketCode;
    private Integer verifyStatus;
}
