package com.ticket.order.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_order")
public class Order {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String orderNo;

    private Long userId;

    private Long eventId;

    private Long sessionId;

    private BigDecimal totalAmount;

    /** 0待支付 1已支付 2已出票 3已退票 4已取消 5已完成 */
    private Integer status;

    /** 退款状态: 0无退款 1待退款 2退款中 3退款成功 4退款失败 */
    private Integer refundStatus;

    private LocalDateTime payTime;

    private LocalDateTime expireTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
