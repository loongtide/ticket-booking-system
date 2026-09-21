package com.ticket.pay.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_pay_record")
public class PayRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String payNo;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private BigDecimal amount;

    /** 1模拟支付宝 2模拟微信 */
    private Integer payChannel;

    /** 0待支付 1支付成功 2已退款 */
    private Integer status;

    private LocalDateTime payTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
