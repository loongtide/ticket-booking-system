package com.ticket.event.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class EventCreateDTO {
    private String title;
    private String description;
    private String posterUrl;
    /** 1演唱会 2话剧 3展览 4体育 5音乐节 */
    private Integer category;
    private String venueName;
    private String city;
    private String address;
    private LocalDateTime saleStartTime;
    private LocalDateTime saleEndTime;
}
