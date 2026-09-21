package com.ticket.event.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_ticket_level")
public class TicketLevel {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    private String levelName;

    private BigDecimal price;

    private Integer totalStock;

    private Integer availableStock;

    /** 0失效 1有效 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
