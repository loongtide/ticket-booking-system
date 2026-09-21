package com.ticket.pay.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ticket.common.exception.BizException;
import com.ticket.pay.dto.PayDTO;
import com.ticket.pay.entity.PayRecord;
import com.ticket.pay.entity.RefundRecord;
import com.ticket.pay.mapper.PayRecordMapper;
import com.ticket.pay.mapper.RefundRecordMapper;
import com.ticket.pay.service.PayService;
import com.ticket.pay.vo.PayRecordVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

@Service
@Slf4j
@RequiredArgsConstructor
public class PayServiceImpl implements PayService {

    private final PayRecordMapper payRecordMapper;
    private final RefundRecordMapper refundRecordMapper;
    private final RocketMQTemplate rocketMQTemplate;

    @Override
    public PayRecordVO createPayment(Long userId, PayDTO dto) {
        // 检查是否已有支付记录
        PayRecord existRecord = payRecordMapper.selectOne(
                new LambdaQueryWrapper<PayRecord>()
                        .eq(PayRecord::getOrderNo, dto.getOrderNo())
                        .eq(PayRecord::getStatus, 0));
        if (existRecord != null) {
            return toVO(existRecord);
        }

        PayRecord record = new PayRecord();
        record.setPayNo(generatePayNo());
        record.setOrderNo(dto.getOrderNo());
        record.setUserId(userId);
        record.setAmount(dto.getAmount());
        record.setPayChannel(dto.getPayChannel());
        record.setStatus(0); // 待支付
        payRecordMapper.insert(record);
        log.info("支付记录创建: payNo={}, orderNo={}", record.getPayNo(), dto.getOrderNo());
        return toVO(record);
    }

    @Override
    @Transactional
    public void simulatePay(Long userId, PayDTO dto) {
        // 查找支付记录
        PayRecord record = payRecordMapper.selectOne(
                new LambdaQueryWrapper<PayRecord>()
                        .eq(PayRecord::getOrderNo, dto.getOrderNo())
                        .eq(PayRecord::getStatus, 0));
        if (record == null) {
            throw new BizException("支付记录不存在");
        }

        // 模拟支付成功
        record.setStatus(1);
        record.setPayTime(LocalDateTime.now());
        payRecordMapper.updateById(record);
        log.info("模拟支付成功: payNo={}, orderNo={}", record.getPayNo(), dto.getOrderNo());

        // 发送 MQ 消息通知订单服务支付成功（异步解耦，替代 Feign 回调）
        try {
            rocketMQTemplate.convertAndSend("PAY_CALLBACK", dto.getOrderNo());
            log.info("发送支付回调MQ消息: orderNo={}", dto.getOrderNo());
        } catch (Exception e) {
            log.error("发送支付回调MQ消息失败: orderNo={}", dto.getOrderNo(), e);
        }
    }

    @Override
    @Transactional
    public void refund(String orderNo, BigDecimal amount, String reason) {
        // 查找原支付记录
        PayRecord payRecord = payRecordMapper.selectOne(
                new LambdaQueryWrapper<PayRecord>()
                        .eq(PayRecord::getOrderNo, orderNo)
                        .eq(PayRecord::getStatus, 1));
        if (payRecord == null) {
            throw new BizException("未找到已支付的记录");
        }

        // 更新支付记录状态
        payRecord.setStatus(2); // 已退款
        payRecordMapper.updateById(payRecord);

        // 创建退款记录
        RefundRecord refund = new RefundRecord();
        refund.setRefundNo(generateRefundNo());
        refund.setPayNo(payRecord.getPayNo());
        refund.setOrderId(payRecord.getOrderId());
        refund.setAmount(amount);
        refund.setReason(reason);
        refund.setStatus(1); // 已退款
        refundRecordMapper.insert(refund);

        log.info("退款成功: orderNo={}, amount={}, reason={}", orderNo, amount, reason);
    }

    @Override
    public PayRecordVO getPayRecord(String orderNo) {
        PayRecord record = payRecordMapper.selectOne(
                new LambdaQueryWrapper<PayRecord>()
                        .eq(PayRecord::getOrderNo, orderNo));
        if (record == null) {
            throw new BizException("支付记录不存在");
        }
        return toVO(record);
    }

    // ==================== 工具方法 ====================

    private PayRecordVO toVO(PayRecord record) {
        PayRecordVO vo = new PayRecordVO();
        BeanUtils.copyProperties(record, vo);
        return vo;
    }

    private String generatePayNo() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int random = ThreadLocalRandom.current().nextInt(100000, 999999);
        return "PAY" + timestamp + random;
    }

    private String generateRefundNo() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int random = ThreadLocalRandom.current().nextInt(100000, 999999);
        return "REF" + timestamp + random;
    }
}
