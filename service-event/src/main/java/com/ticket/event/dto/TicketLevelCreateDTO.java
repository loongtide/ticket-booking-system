package com.ticket.event.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class TicketLevelCreateDTO {
    private Long sessionId;
    /** 区域名称（从固定区域中选择） */
    private String area;
    /** 票档名称（如：大厅一区-普通票） */
    private String levelName;
    private BigDecimal price;
    /** 座位数（自动生成对应数量的座位） */
    private Integer seatCount;
}
