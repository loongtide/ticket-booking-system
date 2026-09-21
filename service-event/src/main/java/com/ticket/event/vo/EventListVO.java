package com.ticket.event.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 活动列表展示VO
 */
@Data
public class EventListVO {
    private Long id;
    private String title;
    private String posterUrl;
    private Integer category;
    private String venueName;
    private String city;
    private String address;
    private Integer status;
    private LocalDateTime saleStartTime;
    private LocalDateTime saleEndTime;
    /** 最低票价（从票档中取） */
    private BigDecimal minPrice;
}
