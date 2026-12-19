package com.example.workorder.security;

import cn.dev33.satoken.stp.StpInterface;
import com.example.workorder.entity.SysUser;
import com.example.workorder.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * Sa-Token 角色数据源：从 sys_user.role 读角色。
 *
 * <p>作品二只需要「简单角色校验」，没有像作品一那样拆出菜单/按钮权限表。</p>
 */
@Component
@RequiredArgsConstructor
public class StpInterfaceImpl implements StpInterface {

    private final SysUserMapper userMapper;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        // 本项目用 @SaCheckRole 做权限控制，不走权限标识
        SysUser user = loadActiveUser(loginId);
        if (user != null && "ADMIN".equals(user.getRole())) {
            return Collections.singletonList("*");
        }
        return Collections.emptyList();
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        SysUser user = loadActiveUser(loginId);
        if (user == null) {
            return Collections.emptyList();
        }
        return Collections.singletonList(user.getRole());
    }

    /** 用户不存在或已停用时返回 null，角色校验自然不通过 */
    private SysUser loadActiveUser(Object loginId) {
        Long userId = Long.valueOf(String.valueOf(loginId));
        SysUser user = userMapper.selectById(userId);
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())) {
            return null;
        }
        return user;
    }
}
