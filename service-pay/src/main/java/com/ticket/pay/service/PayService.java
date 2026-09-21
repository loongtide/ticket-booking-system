package com.ticket.pay.service;

import com.ticket.pay.dto.PayDTO;
import com.ticket.pay.vo.PayRecordVO;

import java.math.BigDecimal;

public interface PayService {

    /** 创建支付记录 */
    PayRecordVO createPayment(Long userId, PayDTO dto);

    /** 模拟支付（直接成功） */
    void simulatePay(Long userId, PayDTO dto);

    /** 发起退款（供订单服务Feign调用） */
    void refund(String orderNo, BigDecimal amount, String reason);

    /** 查询支付记录 */
    PayRecordVO getPayRecord(String orderNo);
}
