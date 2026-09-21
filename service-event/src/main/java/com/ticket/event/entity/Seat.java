package com.ticket.event.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_seat")
public class Seat {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    private Long ticketLevelId;

    private String area;

    private String rowNum;

    private String colNum;

    /** 0可选 1锁定中 2已售出 */
    private Integer status;

    private LocalDateTime lockExpireTime;
}
