package com.ticket.event.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_event")
public class Event {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String description;

    private String posterUrl;

    /** 1演唱会 2话剧 3展览 4体育 5音乐节 */
    private Integer category;

    private String venueName;

    private String city;

    private String address;

    /** 0草稿 1已上架 2已下架 3已结束 */
    private Integer status;

    private LocalDateTime saleStartTime;

    private LocalDateTime saleEndTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
