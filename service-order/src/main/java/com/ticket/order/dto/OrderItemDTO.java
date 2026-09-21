package com.ticket.order.dto;

import lombok.Data;

/**
 * 订单中的单个购票项
 */
@Data
public class OrderItemDTO {
    private Long ticketLevelId;
    private Long seatId;
    private String viewerName;
    private String viewerIdNumber;
}
