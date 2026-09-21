package com.ticket.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ticket.common.exception.BizException;
import com.ticket.common.util.JwtUtil;
import com.ticket.user.dto.RegisterDTO;
import com.ticket.user.dto.ViewerDTO;
import com.ticket.user.entity.User;
import com.ticket.user.entity.Viewer;
import com.ticket.user.mapper.UserMapper;
import com.ticket.user.mapper.ViewerMapper;
import com.ticket.user.service.UserService;
import com.ticket.user.vo.LoginVO;
import com.ticket.user.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final ViewerMapper viewerMapper;
    private final BCryptPasswordEncoder passwordEncoder;

    @Override
    public void register(RegisterDTO dto) {
        // 检查手机号是否已存在
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getPhone, dto.getPhone()));
        if (count > 0) {
            throw new BizException("该手机号已注册");
        }

        // 创建用户
        User user = new User();
        user.setUsername(dto.getPhone()); // 用手机号作为用户名
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setPhone(dto.getPhone());
        user.setNickname(dto.getNickname() != null ? dto.getNickname() : "用户" + dto.getPhone().substring(7));
        user.setStatus(1);
        user.setRole(1); // 默认普通用户
        userMapper.insert(user);
        log.info("用户注册成功: {}", dto.getPhone());
    }

    @Override
    public LoginVO login(String phone, String password) {
        // 用手机号查找用户
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getPhone, phone));
        if (user == null) {
            throw new BizException("手机号或密码错误");
        }

        // 校验密码
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BizException("手机号或密码错误");
        }

        // 检查状态
        if (user.getStatus() == 0) {
            throw new BizException("账号已被禁用");
        }

        // 生成JWT Token（包含角色）
        String token = JwtUtil.generateToken(user.getId(), user.getPhone(), user.getRole());

        // 组装返回
        LoginVO vo = new LoginVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getPhone());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setRole(user.getRole());
        vo.setToken(token);
        return vo;
    }

    @Override
    public UserVO getUserInfo(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        UserVO vo = new UserVO();
        BeanUtils.copyProperties(user, vo);
        return vo;
    }

    @Override
    public void updateUserInfo(Long userId, UserVO userVO) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        // 只允许修改这几个字段
        if (userVO.getNickname() != null) user.setNickname(userVO.getNickname());
        if (userVO.getPhone() != null) user.setPhone(userVO.getPhone());
        if (userVO.getAvatar() != null) user.setAvatar(userVO.getAvatar());
        userMapper.updateById(user);
    }

    @Override
    public void addViewer(Long userId, ViewerDTO dto) {
        Viewer viewer = new Viewer();
        viewer.setUserId(userId);
        viewer.setName(dto.getName());
        viewer.setIdCard(dto.getIdCard());
        viewer.setPhone(dto.getPhone());
        viewerMapper.insert(viewer);
    }

    @Override
    public List<Viewer> listMyViewers(Long userId) {
        return viewerMapper.selectList(
                new LambdaQueryWrapper<Viewer>()
                        .eq(Viewer::getUserId, userId)
                        .orderByDesc(Viewer::getCreateTime));
    }

    @Override
    public void deleteViewer(Long userId, Long viewerId) {
        Viewer viewer = viewerMapper.selectById(viewerId);
        if (viewer == null || !viewer.getUserId().equals(userId)) {
            throw new BizException("观众信息不存在");
        }
        viewerMapper.deleteById(viewerId);
    }
}
