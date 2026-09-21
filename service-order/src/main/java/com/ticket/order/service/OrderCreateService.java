package com.ticket.order.service;

import com.ticket.order.dto.CreateOrderDTO;
import com.ticket.order.entity.OrderItem;

import java.math.BigDecimal;
import java.util.List;

/**
 * 订单创建服务（独立 Service，保证 @Transactional 通过代理生效）
 */
public interface OrderCreateService {

    /**
     * 创建订单（纯 DB 操作，无远程调用）
     * @param userId 用户ID
     * @param dto 订单DTO
     * @param totalAmount 总金额
     * @param orderItems 订单明细列表
     * @return 订单ID
     */
    Long createOrder(Long userId, CreateOrderDTO dto, BigDecimal totalAmount, List<OrderItem> orderItems);
}
