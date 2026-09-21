package com.ticket.event.service;

/**
 * 活动状态变更服务（独立 Service，保证 @Transactional 通过代理生效）
 */
public interface EventStatusService {

    /** 更新活动状态为下架 */
    void updateEventStatusToOffShelf(Long eventId);
}
