package com.ticket.order.feign;

import com.ticket.common.result.R;
import com.ticket.common.vo.TicketLevelVO;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.List;

/**
 * Event服务 Feign 降级处理
 * 当 service-event 不可用时，返回降级结果而非抛异常
 * 注意：不需要 @Component，@FeignClient(fallback=...) 机制会自动注册
 */
@Slf4j
public class EventFeignClientFallback implements EventFeignClient {

    @Override
    public R<?> getEventDetail(Long id) {
        log.error("Event服务不可用，降级处理: getEventDetail({})", id);
        return R.error("活动服务暂时不可用");
    }

    @Override
    public R<TicketLevelVO> getTicketLevelInfo(Long ticketLevelId) {
        log.error("Event服务不可用，降级处理: getTicketLevelInfo({})", ticketLevelId);
        return R.error("活动服务暂时不可用");
    }

    @Override
    public R<?> getSeatMap(Long sessionId, Long ticketLevelId) {
        log.error("Event服务不可用，降级处理: getSeatMap({})", sessionId);
        return R.error("活动服务暂时不可用");
    }

    @Override
    public R<?> getSeatById(Long seatId) {
        log.error("Event服务不可用，降级处理: getSeatById({})", seatId);
        return R.error("活动服务暂时不可用");
    }

    @Override
    public R<Integer> lockSeats(List<Long> seatIds, int lockMinutes) {
        log.error("Event服务不可用，降级处理: lockSeats");
        return R.error("座位锁定服务暂时不可用，请稍后重试");
    }

    @Override
    public R<?> markSeatSold(Long seatId) {
        log.error("Event服务不可用，降级处理: markSeatSold({})", seatId);
        return R.error("活动服务暂时不可用");
    }

    @Override
    public R<?> releaseSeat(Long seatId) {
        log.error("Event服务不可用，降级处理: releaseSeat({})", seatId);
        return R.error("活动服务暂时不可用");
    }

    @Override
    public R<List<Long>> getOffShelfEventIds() {
        log.error("Event服务不可用，降级处理: getOffShelfEventIds");
        return R.ok(Collections.emptyList());
    }
}
