package com.ticket.user.service;

import com.ticket.user.dto.RegisterDTO;
import com.ticket.user.dto.ViewerDTO;
import com.ticket.user.entity.Viewer;
import com.ticket.user.vo.LoginVO;
import com.ticket.user.vo.UserVO;

import java.util.List;

public interface UserService {

    /** 用户注册 */
    void register(RegisterDTO dto);

    /** 用户登录，返回token和用户基本信息 */
    LoginVO login(String username, String password);

    /** 获取用户信息 */
    UserVO getUserInfo(Long userId);

    /** 修改用户信息 */
    void updateUserInfo(Long userId, UserVO userVO);

    /** 添加常用观众 */
    void addViewer(Long userId, ViewerDTO dto);

    /** 获取我的观众列表 */
    List<Viewer> listMyViewers(Long userId);

    /** 删除观众 */
    void deleteViewer(Long userId, Long viewerId);
}
