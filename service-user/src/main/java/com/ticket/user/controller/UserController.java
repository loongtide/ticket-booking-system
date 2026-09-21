package com.ticket.user.controller;

import com.ticket.common.result.R;
import com.ticket.user.dto.LoginDTO;
import com.ticket.user.dto.RegisterDTO;
import com.ticket.user.dto.ViewerDTO;
import com.ticket.user.entity.Viewer;
import com.ticket.user.service.UserService;
import com.ticket.user.vo.LoginVO;
import com.ticket.user.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /** 注册 */
    @PostMapping("/register")
    public R<Void> register(@RequestBody RegisterDTO dto) {
        userService.register(dto);
        return R.ok();
    }

    /** 登录 */
    @PostMapping("/login")
    public R<LoginVO> login(@RequestBody LoginDTO dto) {
        LoginVO vo = userService.login(dto.getPhone(), dto.getPassword());
        return R.ok(vo);
    }

    /** 获取当前用户信息（网关透传userId） */
    @GetMapping("/info")
    public R<UserVO> getUserInfo(@RequestHeader("X-User-Id") Long userId) {
        return R.ok(userService.getUserInfo(userId));
    }

    /** 修改用户信息 */
    @PutMapping("/info")
    public R<Void> updateUserInfo(@RequestHeader("X-User-Id") Long userId,
                                  @RequestBody UserVO userVO) {
        userService.updateUserInfo(userId, userVO);
        return R.ok();
    }

    /** 添加常用观众 */
    @PostMapping("/viewer")
    public R<Void> addViewer(@RequestHeader("X-User-Id") Long userId,
                             @RequestBody ViewerDTO dto) {
        userService.addViewer(userId, dto);
        return R.ok();
    }

    /** 获取我的观众列表 */
    @GetMapping("/viewer/list")
    public R<List<Viewer>> listMyViewers(@RequestHeader("X-User-Id") Long userId) {
        return R.ok(userService.listMyViewers(userId));
    }

    /** 删除观众 */
    @DeleteMapping("/viewer/{viewerId}")
    public R<Void> deleteViewer(@RequestHeader("X-User-Id") Long userId,
                                @PathVariable Long viewerId) {
        userService.deleteViewer(userId, viewerId);
        return R.ok();
    }
}
