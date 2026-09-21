package com.ticket.user.vo;

import lombok.Data;

/**
 * 登录成功返回的VO
 */
@Data
public class LoginVO {

    private Long userId;

    private String username;

    private String nickname;

    private String avatar;

    private Integer role;

    private String token;
}
