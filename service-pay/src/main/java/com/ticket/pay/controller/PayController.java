package com.ticket.pay.controller;

import com.ticket.common.result.R;
import com.ticket.pay.dto.PayDTO;
import com.ticket.pay.service.PayService;
import com.ticket.pay.vo.PayRecordVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/pay")
@RequiredArgsConstructor
public class PayController {

    private final PayService payService;

    /** 创建支付记录 */
    @PostMapping("/create")
    public R<PayRecordVO> createPayment(@RequestHeader("X-User-Id") Long userId,
                                        @RequestBody PayDTO dto) {
        return R.ok(payService.createPayment(userId, dto));
    }

    /** 模拟支付（直接成功） */
    @PostMapping("/simulate")
    public R<Void> simulatePay(@RequestHeader("X-User-Id") Long userId,
                               @RequestBody PayDTO dto) {
        payService.simulatePay(userId, dto);
        return R.ok();
    }

    /** 发起退款（供订单服务Feign调用） */
    @PostMapping("/refund")
    public R<Void> refund(@RequestParam String orderNo,
                          @RequestParam BigDecimal amount,
                          @RequestParam String reason) {
        payService.refund(orderNo, amount, reason);
        return R.ok();
    }

    /** 查询支付记录 */
    @GetMapping("/record")
    public R<PayRecordVO> getPayRecord(@RequestParam String orderNo) {
        return R.ok(payService.getPayRecord(orderNo));
    }
}
