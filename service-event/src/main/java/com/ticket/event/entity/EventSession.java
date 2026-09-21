package com.ticket.event.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_event_session")
public class EventSession {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long eventId;

    private String sessionName;

    private LocalDateTime showTime;

    private LocalDateTime showEndTime;

    /** 1可售 2停售 3已结束 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
