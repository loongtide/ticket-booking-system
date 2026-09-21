package com.ticket.order.feign;

import com.ticket.common.result.R;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;

/**
 * Pay服务 Feign 降级处理
 * 当 service-pay 不可用时，返回降级结果
 * 注意：不需要 @Component，@FeignClient(fallback=...) 机制会自动注册
 */
@Slf4j
public class PayFeignClientFallback implements PayFeignClient {

    @Override
    public R<Void> refund(String orderNo, BigDecimal amount, String reason) {
        log.error("Pay服务不可用，降级处理: refund orderNo={}", orderNo);
        return R.error("支付服务暂时不可用，退款将稍后重试");
    }
}
