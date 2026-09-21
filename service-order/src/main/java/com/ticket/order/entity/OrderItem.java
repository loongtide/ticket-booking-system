package com.ticket.order.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_order_item")
public class OrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Long ticketLevelId;

    private Long seatId;

    private String viewerName;

    private String viewerIdNumber;

    private BigDecimal price;

    private String ticketCode;

    /** 0未验 1已验 */
    private Integer verifyStatus;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
