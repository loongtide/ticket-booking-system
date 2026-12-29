package com.ticket.common.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 票档VO（活动服务与其他服务的共享契约）
 */
@Data
public class TicketLevelVO {
    private Long id;
    private Long sessionId;
    private String levelName;
    private BigDecimal price;
    private Integer totalStock;
    private Integer availableStock;
    /** 座位数（= totalStock，前端编辑用） */
    private Integer seatCount;
    /** 区域（从座位表取） */
    private String area;
}
