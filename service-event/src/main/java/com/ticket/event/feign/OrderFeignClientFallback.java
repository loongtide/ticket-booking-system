package com.ticket.event.feign;

import com.ticket.common.result.R;
import lombok.extern.slf4j.Slf4j;

/**
 * Order服务 Feign 降级处理
 * 当 service-order 不可用时，返回降级结果
 * 注意：不需要 @Component，@FeignClient(fallback=...) 机制会自动注册
 */
@Slf4j
public class OrderFeignClientFallback implements OrderFeignClient {

    @Override
    public R<Integer> adminCancelPendingOrders(Long eventId) {
        log.error("Order服务不可用，降级处理: adminCancelPendingOrders({})", eventId);
        return R.error("订单服务暂时不可用");
    }

    @Override
    public R<Integer> adminMarkOrdersPendingRefund(Long eventId, String reason) {
        log.error("Order服务不可用，降级处理: adminMarkOrdersPendingRefund({})", eventId);
        return R.error("订单服务暂时不可用");
    }

    @Override
    public R<Integer> handleTicketLevelDelete(Long ticketLevelId, String reason) {
        log.error("Order服务不可用，降级处理: handleTicketLevelDelete({})", ticketLevelId);
        return R.error("订单服务暂时不可用");
    }
}
