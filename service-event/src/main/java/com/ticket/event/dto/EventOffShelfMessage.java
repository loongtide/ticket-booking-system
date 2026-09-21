package com.ticket.event.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 活动下架 MQ 消息体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EventOffShelfMessage {
    private Long eventId;
    private String reason;
}
