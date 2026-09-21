package com.ticket.event.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 活动详情VO（包含场次和票档）
 */
@Data
public class EventDetailVO {
    private Long id;
    private String title;
    private String description;
    private String posterUrl;
    private Integer category;
    private String venueName;
    private String city;
    private String address;
    private Integer status;
    private LocalDateTime saleStartTime;
    private LocalDateTime saleEndTime;
    private LocalDateTime createTime;

    /** 场次列表（含票档） */
    private List<SessionDetailVO> sessions;
}
