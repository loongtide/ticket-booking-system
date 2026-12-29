package com.ticket.event.vo;

import com.ticket.common.vo.TicketLevelVO;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 场次详情VO（包含票档列表）
 */
@Data
public class SessionDetailVO {
    private Long id;
    private Long eventId;
    private String sessionName;
    private LocalDateTime showTime;
    private LocalDateTime showEndTime;
    private Integer status;

    /** 该场次下的票档列表 */
    private List<TicketLevelVO> ticketLevels;
}
