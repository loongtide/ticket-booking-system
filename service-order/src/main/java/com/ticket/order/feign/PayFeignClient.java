package com.ticket.order.feign;

import com.ticket.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;

/**
 * 调用支付服务的 Feign 客户端
 */
@FeignClient(value = "service-pay", fallback = PayFeignClientFallback.class)
public interface PayFeignClient {

    /** 发起退款 */
    @PostMapping("/pay/refund")
    R<Void> refund(@RequestParam("orderNo") String orderNo,
                   @RequestParam("amount") BigDecimal amount,
                   @RequestParam("reason") String reason);
}
