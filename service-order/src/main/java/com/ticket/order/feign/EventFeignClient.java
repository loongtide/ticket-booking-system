package com.ticket.order.feign;

import com.ticket.common.result.R;
import com.ticket.common.vo.TicketLevelVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 调用活动服务的 Feign 客户端
 */
@FeignClient(value = "service-event", fallback = EventFeignClientFallback.class)
public interface EventFeignClient {

    @GetMapping("/event/detail/{id}")
    R<?> getEventDetail(@PathVariable("id") Long id);

    @GetMapping("/event/ticket-level/{id}")
    R<TicketLevelVO> getTicketLevelInfo(@PathVariable("id") Long ticketLevelId);

    @GetMapping("/event/seat-map")
    R<?> getSeatMap(@RequestParam("sessionId") Long sessionId,
                    @RequestParam(value = "ticketLevelId", required = false) Long ticketLevelId);

    @GetMapping("/event/seat/{id}")
    R<?> getSeatById(@PathVariable("id") Long seatId);

    /** 批量锁定座位（乐观锁） */
    @PostMapping("/event/seats/lock")
    R<Integer> lockSeats(@RequestParam("seatIds") List<Long> seatIds,
                         @RequestParam(value = "lockMinutes", defaultValue = "15") int lockMinutes);

    /** 标记座位已售（支付回调，1→2） */
    @PutMapping("/event/seat/{id}/sold")
    R<?> markSeatSold(@PathVariable("id") Long seatId);

    /** 释放座位（1→0） */
    @PutMapping("/event/seat/{id}/release")
    R<?> releaseSeat(@PathVariable("id") Long seatId);

    /** 获取所有已下架活动ID（供补偿定时任务调用） */
    @GetMapping("/event/off-shelf-ids")
    R<List<Long>> getOffShelfEventIds();
}
