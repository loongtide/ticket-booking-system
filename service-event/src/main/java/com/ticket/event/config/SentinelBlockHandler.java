package com.ticket.event.config;

import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.ticket.common.result.R;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * Sentinel 限流/降级 统一处理类
 */
@Slf4j
public class SentinelBlockHandler {

    /** 活动列表 - 被限流 */
    public static R<?> listEventsBlock(Integer page, Integer size, Integer category, String city, String keyword, BlockException ex) {
        log.warn("活动列表被限流");
        return R.error("系统繁忙，请稍后重试");
    }

    /** 座位图 - 被限流 */
    public static R<?> getSeatMapBlock(Long sessionId, Long ticketLevelId, BlockException ex) {
        log.warn("座位图查询被限流: sessionId={}", sessionId);
        return R.error("系统繁忙，请稍后重试");
    }

    /** 锁定座位 - 被限流 */
    public static R<Integer> lockSeatsBlock(List<Long> seatIds, int lockMinutes, BlockException ex) {
        log.warn("座位锁定被限流");
        return R.error("系统繁忙，请稍后重试");
    }
}
