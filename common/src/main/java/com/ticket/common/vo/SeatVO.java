package com.ticket.common.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 座位信息VO（活动服务与其他服务的共享契约）
 */
@Data
public class SeatVO {
    private Long id;
    private Long sessionId;
    private Long ticketLevelId;
    private String area;
    private String rowNum;
    private String colNum;
    /** 0可选 1锁定中 2已售出 */
    private Integer status;
    /** 锁定过期时间（锁定中状态时有值） */
    private LocalDateTime lockExpireTime;
}
