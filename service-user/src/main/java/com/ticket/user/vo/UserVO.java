package com.ticket.user.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户信息VO（不暴露密码）
 */
@Data
public class UserVO {

    private Long id;

    private String username;

    private String phone;

    private String nickname;

    private String avatar;

    private Integer status;

    private Integer role;

    private LocalDateTime createTime;
}
