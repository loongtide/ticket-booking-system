package com.ticket.event.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SessionCreateDTO {
    private Long eventId;
    private String sessionName;
    private LocalDateTime showTime;
    private LocalDateTime showEndTime;
}
