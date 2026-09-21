package com.ticket.common.constant;

/**
// * Redis Key 常量定义
 */
public class RedisConstant {

    /** 活动详情缓存前缀 */
    public static final String EVENT_DETAIL_PREFIX = "event:detail:";

    /** 场次信息缓存前缀 */
    public static final String SESSION_PREFIX = "event:session:";

    /** 座位状态 key 前缀 */
    public static final String SEAT_STATUS_PREFIX = "seat:status:";

    /** 座位锁 key 前缀 */
    public static final String SEAT_LOCK_PREFIX = "seat:lock:";

    /** 订单幂等 key 前缀 */
    public static final String ORDER_IDEMPOTENT_PREFIX = "order:idempotent:";

    /** 用户 token 前缀 */
    public static final String USER_TOKEN_PREFIX = "user:token:";

    /** 座位锁过期时间（秒）- 15分钟 */
    public static final long SEAT_LOCK_EXPIRE = 15 * 60;

    /** 订单支付超时时间（秒）- 15分钟 */
    public static final long ORDER_PAY_EXPIRE = 15 * 60;
}
