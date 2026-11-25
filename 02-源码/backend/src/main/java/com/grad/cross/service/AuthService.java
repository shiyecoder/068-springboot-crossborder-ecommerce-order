package com.grad.cross.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.grad.cross.common.BizException;
import com.grad.cross.common.JwtUtil;
import com.grad.cross.common.UserContext;
import com.grad.cross.dto.Reqs;
import com.grad.cross.entity.*;
import com.grad.cross.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 认证与个人中心。
 *
 * 登录流程：校验账号密码（BCrypt）→ 取角色与数据范围 → 按角色取菜单树 → 签发 JWT。
 * 菜单在登录响应里一次下发（前端据此渲染侧边栏），避免前端用无 token 请求拿到空菜单。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final LogService logService;

    public Map<String, Object> login(Reqs.Login req) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, req.username()).last("limit 1"));
        if (user == null || !passwordEncoder.matches(req.password(), user.getPassword())) {
            throw new BizException(4000, "账号或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(4000, "账号已停用，请联系管理员");
        }
        SysUserRole ur = userRoleMapper.selectOne(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, user.getId()).last("limit 1"));
        SysRole role = ur == null ? null : roleMapper.selectById(ur.getRoleId());
        String roleCode = role == null ? UserContext.ROLE_BUYER : role.getRoleCode();

        UserContext.CurrentUser cu = new UserContext.CurrentUser(user.getId(), user.getUsername(),
                user.getRealName(), roleCode, role == null ? null : role.getId(),
                user.getDeptName(), role == null ? "本人" : scopeText(role.getDataScope()));
        String token = jwtUtil.create(cu);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", token);
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("id", user.getId());
        info.put("username", user.getUsername());
        info.put("realName", user.getRealName());
        info.put("avatar", user.getAvatar());
        info.put("phone", user.getPhone());
        info.put("email", user.getEmail());
        info.put("deptName", user.getDeptName());
        info.put("roleCode", roleCode);
        info.put("roleName", role == null ? "普通用户" : role.getRoleName());
        info.put("dataScope", cu.dataScope());
        data.put("user", info);
        data.put("menus", menusOf(role == null ? null : role.getId()));
        data.put("perms", permsOf(role == null ? null : role.getId()));
        logService.log("系统管理", "登录", user.getUsername(), "账号登录成功", user.getId(), user.getRealName());
        return data;
    }

    private String scopeText(String scope) {
        if (scope == null) {
            return "本人";
        }
        return switch (scope) {
            case "ALL" -> "全部数据";
            case "DEPT" -> "本部门";
            default -> "本人";
        };
    }

    /** 按角色取可见目录与菜单，组装两级树（前端侧边栏只需要两级） */
    public List<Map<String, Object>> menusOf(Long roleId) {
        if (roleId == null) {
            return List.of();
        }
        List<Long> ids = roleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                        .eq(SysRoleMenu::getRoleId, roleId)).stream()
                .map(SysRoleMenu::getMenuId).collect(Collectors.toList());
        if (ids.isEmpty()) {
            return List.of();
        }
        List<SysMenu> all = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .in(SysMenu::getId, ids).eq(SysMenu::getStatus, 1).ne(SysMenu::getType, "BUTTON")
                .orderByAsc(SysMenu::getSortNo));
        Map<Long, List<SysMenu>> byParent = all.stream()
                .collect(Collectors.groupingBy(SysMenu::getParentId, LinkedHashMap::new, Collectors.toList()));
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysMenu root : byParent.getOrDefault(0L, List.of())) {
            if (root.getVisible() != null && root.getVisible() == 0) {
                continue;
            }
            Map<String, Object> dir = new LinkedHashMap<>();
            dir.put("id", root.getId());
            dir.put("name", root.getMenuName());
            dir.put("path", root.getPath());
            dir.put("icon", root.getIcon());
            dir.put("type", root.getType());
            List<Map<String, Object>> children = new ArrayList<>();
            for (SysMenu child : byParent.getOrDefault(root.getId(), List.of())) {
                if (child.getVisible() != null && child.getVisible() == 0) {
                    continue;
                }
                Map<String, Object> c = new LinkedHashMap<>();
                c.put("id", child.getId());
                c.put("name", child.getMenuName());
                c.put("path", child.getPath());
                c.put("component", child.getComponent());
                c.put("perms", child.getPerms());
                c.put("icon", child.getIcon());
                c.put("type", child.getType());
                children.add(c);
            }
            if (children.isEmpty() && !"MENU".equals(root.getType())) {
                continue;
            }
            dir.put("children", children);
            out.add(dir);
        }
        return out;
    }

    public List<String> permsOf(Long roleId) {
        if (roleId == null) {
            return List.of();
        }
        List<Long> ids = roleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                        .eq(SysRoleMenu::getRoleId, roleId)).stream()
                .map(SysRoleMenu::getMenuId).collect(Collectors.toList());
        if (ids.isEmpty()) {
            return List.of();
        }
        return menuMapper.selectList(new LambdaQueryWrapper<SysMenu>().in(SysMenu::getId, ids)).stream()
                .map(SysMenu::getPerms).filter(Objects::nonNull).distinct().collect(Collectors.toList());
    }

    public Map<String, Object> me() {
        SysUser u = userMapper.selectById(UserContext.get().userId());
        if (u == null) {
            throw new BizException(4010, "登录已失效");
        }
        u.setPassword(null);
        Long roleId = UserContext.roleId();
        SysRole role = roleId == null ? null : roleMapper.selectById(roleId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("user", u);
        m.put("roleName", role == null ? "普通用户" : role.getRoleName());
        m.put("roleCode", role == null ? UserContext.ROLE_BUYER : role.getRoleCode());
        m.put("dataScope", UserContext.dataScope());
        m.put("menus", menusOf(roleId));
        m.put("perms", permsOf(roleId));
        return m;
    }

    public void updateProfile(Reqs.Profile req) {
        SysUser u = userMapper.selectById(UserContext.get().userId());
        if (u == null) {
            throw new BizException(4010, "登录已失效");
        }
        if (req.realName() != null && !req.realName().isBlank()) {
            u.setRealName(req.realName());
        }
        u.setPhone(req.phone());
        u.setEmail(req.email());
        if (req.avatar() != null && !req.avatar().isBlank()) {
            u.setAvatar(req.avatar());
        }
        u.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(u);
        logService.log("个人中心", "修改资料", u.getUsername(), "更新个人资料与头像", u.getId(), u.getRealName());
    }

    public void changePassword(Reqs.Password req) {
        SysUser u = userMapper.selectById(UserContext.get().userId());
        if (u == null) {
            throw new BizException(4010, "登录已失效");
        }
        if (!passwordEncoder.matches(req.oldPassword(), u.getPassword())) {
            throw new BizException(4000, "当前密码不正确");
        }
        u.setPassword(passwordEncoder.encode(req.newPassword()));
        u.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(u);
        logService.log("个人中心", "修改密码", u.getUsername(), "修改登录密码", u.getId(), u.getRealName());
    }
}
