package com.ticket.event.constant;

import java.util.Arrays;
import java.util.List;

/**
 * 固定座位区域常量
 * 管理员添加票档时只能从这些区域中选择
 */
public class SeatAreaConstant {

    /** 固定区域列表 */
    public static final List<String> AREAS = Arrays.asList(
            "大厅一区",
            "大厅二区",
            "大厅三区",
            "VIP区",
            "内场A区",
            "内场B区"
    );

    private SeatAreaConstant() {}
}
