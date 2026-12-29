package com.ticket.event.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ticket.common.exception.BizException;
import com.ticket.common.result.R;
import com.ticket.common.vo.SeatVO;
import com.ticket.common.vo.TicketLevelVO;
import com.ticket.event.config.SentinelBlockHandler;
import com.ticket.event.dto.EventCreateDTO;
import com.ticket.event.dto.SeatGenerateDTO;
import com.ticket.event.dto.SessionCreateDTO;
import com.ticket.event.dto.TicketLevelCreateDTO;
import com.ticket.event.service.EventService;
import com.ticket.event.vo.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/event")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;

    // ==================== 活动接口 ====================

    /** 活动列表（分页 + 筛选，限流保护） */
    @GetMapping("/list")
    @SentinelResource(value = "listEvents",
            blockHandlerClass = SentinelBlockHandler.class,
            blockHandler = "listEventsBlock")
    public R<Page<EventListVO>> listEvents(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) Integer category,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String keyword) {
        return R.ok(eventService.listEvents(page, size, category, city, keyword));
    }

    /** 活动详情（含场次 + 票档） */
    @GetMapping("/detail/{id}")
    public R<EventDetailVO> getEventDetail(@PathVariable Long id) {
        return R.ok(eventService.getEventDetail(id));
    }

    /** 创建活动 */
    @PostMapping("/create")
    public R<Long> createEvent(@RequestBody EventCreateDTO dto) {
        return R.ok(eventService.createEvent(dto));
    }

    /** 上架活动 */
    @PutMapping("/{id}/on-shelf")
    public R<Void> onShelf(@PathVariable Long id) {
        eventService.onShelf(id);
        return R.ok();
    }

    /** 下架活动 */
    @PutMapping("/{id}/off-shelf")
    public R<Void> offShelf(@PathVariable Long id) {
        eventService.offShelf(id);
        return R.ok();
    }

    // ==================== 场次接口 ====================

    /** 添加场次 */
    @PostMapping("/session")
    public R<Long> addSession(@RequestBody SessionCreateDTO dto) {
        return R.ok(eventService.addSession(dto));
    }

    /** 获取场次详情（含票档） */
    @GetMapping("/session/{id}")
    public R<SessionDetailVO> getSessionDetail(@PathVariable Long id) {
        return R.ok(eventService.getSessionDetail(id));
    }

    // ==================== 票档接口 ====================

    /** 添加票档 */
    @PostMapping("/ticket-level")
    public R<Long> addTicketLevel(@RequestBody TicketLevelCreateDTO dto) {
        return R.ok(eventService.addTicketLevel(dto));
    }

    /** 查询票档信息（供Feign调用） */
    @GetMapping("/ticket-level/{id}")
    public R<TicketLevelVO> getTicketLevelInfo(@PathVariable Long id) {
        return R.ok(eventService.getTicketLevelInfo(id));
    }

    /** 获取固定座位区域列表 */
    @GetMapping("/seat-areas")
    public R<List<String>> getSeatAreas() {
        return R.ok(eventService.getSeatAreas());
    }

    // ==================== 座位接口 ====================

    /** 查询座位图（按场次，限流保护） */
    @GetMapping("/seat-map")
    @SentinelResource(value = "getSeatMap",
            blockHandlerClass = SentinelBlockHandler.class,
            blockHandler = "getSeatMapBlock")
    public R<List<SeatVO>> getSeatMap(
            @RequestParam Long sessionId,
            @RequestParam(required = false) Long ticketLevelId) {
        return R.ok(eventService.getSeatMap(sessionId, ticketLevelId));
    }

    /** 查询座位图（按票档） */
    @GetMapping("/seats/{ticketLevelId}")
    public R<List<SeatVO>> getSeatsByLevel(@PathVariable Long ticketLevelId) {
        return R.ok(eventService.getSeatsByLevel(ticketLevelId));
    }

    /** 查询单个座位 */
    @GetMapping("/seat/{id}")
    public R<SeatVO> getSeatById(@PathVariable Long id) {
        return R.ok(eventService.getSeatById(id));
    }

    /** 批量锁定座位（乐观锁防超卖，限流保护） */
    @PostMapping("/seats/lock")
    @SentinelResource(value = "lockSeats",
            blockHandlerClass = SentinelBlockHandler.class,
            blockHandler = "lockSeatsBlock")
    public R<Integer> lockSeats(@RequestParam List<Long> seatIds,
                                @RequestParam(defaultValue = "15") int lockMinutes) {
        int locked = eventService.lockSeats(seatIds, lockMinutes);
        if (locked != seatIds.size()) {
            throw new BizException("部分座位已被抢占，请重新选择");
        }
        return R.ok(locked);
    }

    /** 标记座位已售（支付成功后调用，1→2） */
    @PutMapping("/seat/{id}/sold")
    public R<Void> markSeatSold(@PathVariable Long id) {
        eventService.markSeatSold(id);
        return R.ok();
    }

    /** 释放座位 */
    @PutMapping("/seat/{id}/release")
    public R<Void> releaseSeat(@PathVariable Long id) {
        eventService.releaseSeat(id);
        return R.ok();
    }

    /** 获取所有已下架活动ID（供Order服务补偿定时任务调用） */
    @GetMapping("/off-shelf-ids")
    public R<List<Long>> getOffShelfEventIds() {
        return R.ok(eventService.getOffShelfEventIds());
    }

    /** 管理端：生成座位 */
    @PostMapping("/admin/generate-seats")
    public R<Void> generateSeats(@RequestBody SeatGenerateDTO dto) {
        eventService.generateSeats(dto);
        return R.ok();
    }

    // ==================== 管理端接口 ====================

    /** 管理端：活动列表（所有状态 + 模糊搜索） */
    @GetMapping("/admin/list")
    public R<Page<EventListVO>> adminListEvents(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        return R.ok(eventService.adminListEvents(page, size, keyword, status));
    }

    /** 管理端：修改活动 */
    @PutMapping("/admin/{id}")
    public R<Void> updateEvent(@PathVariable Long id, @RequestBody EventCreateDTO dto) {
        eventService.updateEvent(id, dto);
        return R.ok();
    }

    /** 管理端：删除活动 */
    @DeleteMapping("/admin/{id}")
    public R<Void> deleteEvent(@PathVariable Long id) {
        eventService.deleteEvent(id);
        return R.ok();
    }

    /** 管理端：删除场次 */
    @DeleteMapping("/admin/session/{id}")
    public R<Void> deleteSession(@PathVariable Long id) {
        eventService.deleteSession(id);
        return R.ok();
    }

    /** 管理端：删除票档 */
    @DeleteMapping("/admin/ticket-level/{id}")
    public R<Void> deleteTicketLevel(@PathVariable Long id) {
        eventService.deleteTicketLevel(id);
        return R.ok();
    }
}
