package com.ticket.order.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.ticket.common.result.R;
import com.ticket.order.config.SentinelBlockHandler;
import com.ticket.order.dto.CreateOrderDTO;
import com.ticket.order.service.OrderService;
import com.ticket.order.vo.OrderDetailVO;
import com.ticket.order.vo.OrderListVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    /** 创建订单（限流保护：热点参数 userId） */
    @PostMapping("/create")
    @SentinelResource(value = "createOrder",
            blockHandlerClass = SentinelBlockHandler.class,
            blockHandler = "createOrderBlock")
    public R<Long> createOrder(@RequestHeader("X-User-Id") Long userId,
                               @RequestBody CreateOrderDTO dto) {
        Long orderId = orderService.createOrder(userId, dto);
        return R.ok(orderId);
    }

    /** 我的订单列表（限流保护） */
    @GetMapping("/list")
    @SentinelResource(value = "listOrders",
            blockHandlerClass = SentinelBlockHandler.class,
            blockHandler = "listOrdersBlock")
    public R<List<OrderListVO>> listMyOrders(@RequestHeader("X-User-Id") Long userId,
                                             @RequestParam(required = false) Integer status) {
        return R.ok(orderService.listMyOrders(userId, status));
    }

    /** 订单详情 */
    @GetMapping("/{orderId}")
    public R<OrderDetailVO> getOrderDetail(@RequestHeader("X-User-Id") Long userId,
                                           @PathVariable Long orderId) {
        return R.ok(orderService.getOrderDetail(userId, orderId));
    }

    /** 模拟支付（限流保护） */
    @PostMapping("/{orderId}/fake-pay")
    @SentinelResource(value = "fakePay",
            blockHandlerClass = SentinelBlockHandler.class,
            blockHandler = "fakePayBlock")
    public R<Void> fakePay(@RequestHeader("X-User-Id") Long userId,
                           @PathVariable Long orderId) {
        orderService.fakePay(userId, orderId);
        return R.ok();
    }

    /** 取消订单 */
    @PutMapping("/{orderId}/cancel")
    public R<Void> cancelOrder(@RequestHeader("X-User-Id") Long userId,
                               @PathVariable Long orderId) {
        orderService.cancelOrder(userId, orderId);
        return R.ok();
    }

    /** 支付成功回调（供支付服务Feign调用，内部接口不限流） */
    @PostMapping("/pay-callback")
    public R<Void> payCallback(@RequestParam("orderNo") String orderNo) {
        orderService.payCallback(orderNo);
        return R.ok();
    }

    /** 申请退票（限流保护） */
    @PostMapping("/{orderId}/refund")
    @SentinelResource(value = "refundOrder",
            blockHandlerClass = SentinelBlockHandler.class,
            blockHandler = "refundOrderBlock")
    public R<Void> refundOrder(@RequestHeader("X-User-Id") Long userId,
                               @PathVariable Long orderId,
                               @RequestParam String reason) {
        orderService.refundOrder(userId, orderId, reason);
        return R.ok();
    }

    // ==================== 活动下架相关（供Event服务Feign调用，内部接口不限流） ====================

    @PostMapping("/admin/cancel-pending/{eventId}")
    public R<Integer> adminCancelPendingOrders(@PathVariable Long eventId) {
        return R.ok(orderService.adminCancelPendingOrders(eventId));
    }

    @PostMapping("/admin/mark-pending-refund/{eventId}")
    public R<Integer> adminMarkOrdersPendingRefund(@PathVariable Long eventId,
                                                    @RequestParam String reason) {
        return R.ok(orderService.adminMarkOrdersPendingRefund(eventId, reason));
    }

    @PostMapping("/admin/handle-ticket-level-delete/{ticketLevelId}")
    public R<Integer> handleTicketLevelDelete(@PathVariable Long ticketLevelId,
                                              @RequestParam(defaultValue = "票档删除自动退票") String reason) {
        return R.ok(orderService.handleTicketLevelDelete(ticketLevelId, reason));
    }
}
