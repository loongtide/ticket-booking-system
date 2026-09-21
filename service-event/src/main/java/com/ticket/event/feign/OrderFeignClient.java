package com.ticket.event.feign;

import com.ticket.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 调用订单服务的 Feign 客户端
 */
@FeignClient(value = "service-order", fallback = OrderFeignClientFallback.class)
public interface OrderFeignClient {

    /** 管理员批量取消待支付订单（活动下架时调用） */
    @PostMapping("/order/admin/cancel-pending/{eventId}")
    R<Integer> adminCancelPendingOrders(@PathVariable("eventId") Long eventId);

    /** 管理员批量标记已支付订单为待退款（活动下架时调用） */
    @PostMapping("/order/admin/mark-pending-refund/{eventId}")
    R<Integer> adminMarkOrdersPendingRefund(@PathVariable("eventId") Long eventId,
                                            @RequestParam("reason") String reason);

    /** 删除票档时处理关联订单 */
    @PostMapping("/order/admin/handle-ticket-level-delete/{ticketLevelId}")
    R<Integer> handleTicketLevelDelete(@PathVariable("ticketLevelId") Long ticketLevelId,
                                       @RequestParam(value = "reason", defaultValue = "票档删除自动退票") String reason);
}
