package com.ticket.pay.feign;

import com.ticket.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 调用订单服务的 Feign 客户端（支付成功后回调）
 */
@FeignClient(value = "service-order")
public interface OrderFeignClient {

    /** 支付成功回调 */
    @PostMapping("/order/pay-callback")
    R<Void> payCallback(@RequestParam("orderNo") String orderNo);
}
