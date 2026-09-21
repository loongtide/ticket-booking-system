package com.ticket.event.dto;

import lombok.Data;

/**
 * 座位生成DTO
 */
@Data
public class SeatGenerateDTO {
    private Long sessionId;
    private Long ticketLevelId;
    /** 区域名称，如：内场VIP、看台A区 */
    private String area;
    /** 行数 */
    private Integer rows;
    /** 每行座位数 */
    private Integer cols;
}
