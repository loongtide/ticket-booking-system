package com.ticket.order.service;

import com.ticket.order.dto.CreateOrderDTO;
import com.ticket.order.vo.OrderDetailVO;
import com.ticket.order.vo.OrderListVO;

import java.util.List;

public interface OrderService {

    /** 创建订单（扣库存 + 生成订单号 + 设置过期时间） */
    Long createOrder(Long userId, CreateOrderDTO dto);

    /** 我的订单列表 */
    List<OrderListVO> listMyOrders(Long userId, Integer status);

    /** 订单详情 */
    OrderDetailVO getOrderDetail(Long userId, Long orderId);

    /** 模拟支付（直接确认） */
    void fakePay(Long userId, Long orderId);

    /** 取消订单（恢复库存） */
    void cancelOrder(Long userId, Long orderId);

    /** 支付成功回调（更新订单状态） */
    void payCallback(String orderNo);

    /** 申请退票（恢复库存 + 触发退款） */
    void refundOrder(Long userId, Long orderId, String reason);

    // ==================== 活动下架相关 ====================

    /** 管理员批量取消待支付订单（活动下架时调用） */
    int adminCancelPendingOrders(Long eventId);

    /** 管理员批量标记已支付订单为待退款 + 生成退款记录（活动下架时调用） */
    int adminMarkOrdersPendingRefund(Long eventId, String reason);

    // ==================== 票档删除相关 ====================

    /** 删除票档时：取消含该票档的待支付订单 + 标记已支付订单待退款 */
    int handleTicketLevelDelete(Long ticketLevelId, String reason);
}
