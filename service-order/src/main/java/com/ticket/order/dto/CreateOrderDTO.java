package com.ticket.order.dto;

import lombok.Data;

import java.util.List;

/**
 * 创建订单入参
 */
@Data
public class CreateOrderDTO {
    private Long eventId;
    private Long sessionId;
    /** 前端生成的唯一请求ID（幂等用） */
    private String requestId;
    /** 购票项列表 */
    private List<OrderItemDTO> items;
    /** 观演人 ID 列表 */
    private List<Long> viewerIds;
}
