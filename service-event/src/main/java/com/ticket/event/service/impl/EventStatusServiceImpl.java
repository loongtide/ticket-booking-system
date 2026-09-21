package com.ticket.event.service.impl;

import com.ticket.common.exception.BizException;
import com.ticket.event.entity.Event;
import com.ticket.event.mapper.EventMapper;
import com.ticket.event.service.EventStatusService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 活动状态变更服务实现
 * 独立 Service 保证 @Transactional 通过 Spring AOP 代理生效
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EventStatusServiceImpl implements EventStatusService {

    private final EventMapper eventMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateEventStatusToOffShelf(Long eventId) {
        Event event = eventMapper.selectById(eventId);
        if (event == null) {
            throw new BizException("活动不存在");
        }
        if (event.getStatus() == 2) {
            throw new BizException("活动已下架");
        }
        event.setStatus(2); // 下架
        eventMapper.updateById(event);
        log.info("活动状态更新为下架: eventId={}", eventId);
    }
}
