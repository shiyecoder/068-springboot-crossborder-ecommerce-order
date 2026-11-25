package com.grad.cross.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.grad.cross.common.BizException;
import com.grad.cross.common.PageResult;
import com.grad.cross.common.UserContext;
import com.grad.cross.dto.Reqs;
import com.grad.cross.entity.*;
import com.grad.cross.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 系统管理：用户、角色、菜单（含为角色分配菜单）。
 * 需求「菜单管理/分配菜单里隐藏菜单管理选项」在前端菜单树里过滤，后端仍保留数据。
 */
@Service
@RequiredArgsConstructor
public class SystemService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysDictTypeMapper dictTypeMapper;
    private final SysDictDataMapper dictDataMapper;
    private final SysNoticeMapper noticeMapper;
    private final LogService logService;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    public PageResult<Map<String, Object>> userPage(long page, long size, String keyword, Long roleId,
                                                    Integer status) {
        LambdaQueryWrapper<SysUser> w = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            w.and(q -> q.like(SysUser::getUsername, keyword).or().like(SysUser::getRealName, keyword)
                    .or().like(SysUser::getPhone, keyword));
        }
        if (status != null) {
            w.eq(SysUser::getStatus, status);
        }
        if (roleId != null) {
            List<Long> ids = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                            .eq(SysUserRole::getRoleId, roleId)).stream()
                    .map(SysUserRole::getUserId).collect(Collectors.toList());
            if (ids.isEmpty()) {
                return PageResult.of(0, page, size, List.of());
            }
            w.in(SysUser::getId, ids);
        }
        w.orderByAsc(SysUser::getId);
        long total = userMapper.selectCount(w);
        List<Map<String, Object>> views = new ArrayList<>();
        for (SysUser u : userMapper.selectList(w.last("limit " + size + " offset " + (page - 1) * size))) {
            SysUserRole ur = userRoleMapper.selectOne(new LambdaQueryWrapper<SysUserRole>()
                    .eq(SysUserRole::getUserId, u.getId()).last("limit 1"));
            SysRole role = ur == null ? null : roleMapper.selectById(ur.getRoleId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("realName", u.getRealName());
            m.put("phone", u.getPhone());
            m.put("email", u.getEmail());
            m.put("avatar", u.getAvatar());
            m.put("deptName", u.getDeptName());
            m.put("roleId", role == null ? null : role.getId());
            m.put("roleName", role == null ? "-" : role.getRoleName());
            m.put("dataScope", role == null ? "-" : role.getDataScope());
            m.put("status", u.getStatus());
            m.put("createTime", u.getCreateTime());
            views.add(m);
        }
        return PageResult.of(total, page, size, views);
    }

    public List<Map<String, Object>> roles() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysRole r : roleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId))) {
            long menus = roleMenuMapper.selectCount(new LambdaQueryWrapper<SysRoleMenu>()
                    .eq(SysRoleMenu::getRoleId, r.getId()));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("roleName", r.getRoleName());
            m.put("roleCode", r.getRoleCode());
            m.put("dataScope", r.getDataScope());
            m.put("menuCount", menus);
            m.put("status", r.getStatus());
            m.put("remark", r.getRemark());
            out.add(m);
        }
        return out;
    }

    /** 全部菜单（树），分配菜单页用；隐藏项 visible=0 仍返回，由前端按需过滤 */
    public List<Map<String, Object>> menuTree() {
        List<SysMenu> all = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .orderByAsc(SysMenu::getParentId).orderByAsc(SysMenu::getSortNo));
        Map<Long, List<SysMenu>> byParent = all.stream()
                .collect(Collectors.groupingBy(SysMenu::getParentId, LinkedHashMap::new, Collectors.toList()));
        List<Map<String, Object>> roots = new ArrayList<>();
        for (SysMenu m : byParent.getOrDefault(0L, List.of())) {
            roots.add(menuNode(m, byParent));
        }
        return roots;
    }

    private Map<String, Object> menuNode(SysMenu m, Map<Long, List<SysMenu>> byParent) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("id", m.getId());
        node.put("parentId", m.getParentId());
        node.put("menuName", m.getMenuName());
        node.put("path", m.getPath());
        node.put("component", m.getComponent());
        node.put("perms", m.getPerms());
        node.put("type", m.getType());
        node.put("visible", m.getVisible());
        node.put("sortNo", m.getSortNo());
        List<Map<String, Object>> children = byParent.getOrDefault(m.getId(), List.of()).stream()
                .map(c -> menuNode(c, byParent)).collect(Collectors.toList());
        node.put("children", children);
        return node;
    }

    public List<Long> roleMenuIds(Long roleId) {
        return roleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                .eq(SysRoleMenu::getRoleId, roleId)).stream()
                .map(SysRoleMenu::getMenuId).collect(Collectors.toList());
    }

    @Transactional
    public void assignMenus(Long roleId, List<Long> menuIds) {
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, roleId));
        for (Long mid : menuIds) {
            SysRoleMenu rm = new SysRoleMenu();
            rm.setRoleId(roleId);
            rm.setMenuId(mid);
            roleMenuMapper.insert(rm);
        }
        logService.log("系统管理", "分配菜单", "ROLE" + roleId, "分配 " + menuIds.size() + " 个菜单", null, null);
    }

    public List<SysRole> myRoles() {
        List<SysUserRole> urs = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, UserContext.get().userId()));
        if (urs.isEmpty()) {
            return List.of();
        }
        return roleMapper.selectBatchIds(urs.stream().map(SysUserRole::getRoleId).collect(Collectors.toList()));
    }

    // ---------------- 用户维护 ----------------

    /**
     * 新增或修改用户。id 为空走新增（初始密码必填，8-20 位）；
     * 修改时 password 留空表示不改密码；角色为单角色，保存时整组替换。
     */
    @Transactional
    public Long saveUser(Long id, Reqs.SysUser req) {
        SysUser sameName = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, req.username()).last("limit 1"));
        if (sameName != null && !sameName.getId().equals(id)) {
            throw new BizException(4001, "账号 " + req.username() + " 已存在");
        }
        SysUser u;
        if (id == null) {
            if (req.password() == null || req.password().length() < 8 || req.password().length() > 20) {
                throw new BizException(4002, "初始密码需 8-20 位");
            }
            u = new SysUser();
            u.setUsername(req.username());
            u.setPassword(passwordEncoder.encode(req.password()));
            u.setCreditScore(100);
            u.setCreateBy(UserContext.get() == null ? null : UserContext.get().userId());
        } else {
            u = userMapper.selectById(id);
            if (u == null) {
                throw new BizException(4004, "用户不存在");
            }
            // 不允许把唯一的管理员改成停用，避免锁死系统
            if (UserContext.ROLE_ADMIN.equals(UserContext.roleCode()) && u.getId().equals(UserContext.get().userId())
                    && req.status() != null && req.status() == 0) {
                throw new BizException(4003, "不能停用当前登录账号");
            }
            if (req.password() != null && !req.password().isBlank()) {
                if (req.password().length() < 8 || req.password().length() > 20) {
                    throw new BizException(4002, "密码需 8-20 位");
                }
                u.setPassword(passwordEncoder.encode(req.password()));
            }
            u.setUpdateBy(UserContext.get() == null ? null : UserContext.get().userId());
        }
        u.setRealName(req.realName());
        u.setPhone(req.phone());
        u.setEmail(req.email());
        u.setAvatar(req.avatar());
        u.setDeptName(req.deptName());
        u.setRemark(req.remark());
        u.setStatus(req.status() == null ? 1 : req.status());
        if (id == null) {
            userMapper.insert(u);
        } else {
            userMapper.updateById(u);
        }
        if (req.roleId() != null) {
            userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, u.getId()));
            SysUserRole ur = new SysUserRole();
            ur.setUserId(u.getId());
            ur.setRoleId(req.roleId());
            userRoleMapper.insert(ur);
        }
        logService.log("系统管理", id == null ? "新增用户" : "修改用户", "USER" + u.getId(),
                req.username() + " / " + req.realName(), null, null);
        return u.getId();
    }

    /** 删除用户：逻辑删除 + 清角色关联；不允许删自己，也不允许删最后一个管理员 */
    @Transactional
    public void deleteUser(Long id) {
        SysUser u = userMapper.selectById(id);
        if (u == null) {
            throw new BizException(4004, "用户不存在");
        }
        if (u.getId().equals(UserContext.get().userId())) {
            throw new BizException(4003, "不能删除当前登录账号");
        }
        SysUserRole ur = userRoleMapper.selectOne(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, id).last("limit 1"));
        if (ur != null) {
            SysRole r = roleMapper.selectById(ur.getRoleId());
            if (r != null && UserContext.ROLE_ADMIN.equals(r.getRoleCode())) {
                long admins = userRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRole>()
                        .eq(SysUserRole::getRoleId, r.getId()));
                if (admins <= 1) {
                    throw new BizException(4003, "系统至少保留一个管理员账号");
                }
            }
        }
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
        userMapper.deleteById(id);
        logService.log("系统管理", "删除用户", "USER" + id, u.getUsername(), null, null);
    }

    /** 重置密码：管理员操作，重置为统一初始密码并留痕 */
    public void resetPassword(Long id) {
        SysUser u = userMapper.selectById(id);
        if (u == null) {
            throw new BizException(4004, "用户不存在");
        }
        String init = "Cross@2026";
        u.setPassword(passwordEncoder.encode(init));
        userMapper.updateById(u);
        logService.log("系统管理", "重置密码", "USER" + id, u.getUsername() + " 重置为初始密码", null, null);
    }

    public void toggleUser(Long id, Integer status) {
        SysUser u = userMapper.selectById(id);
        if (u == null) {
            throw new BizException(4004, "用户不存在");
        }
        if (u.getId().equals(UserContext.get().userId()) && status == 0) {
            throw new BizException(4003, "不能停用当前登录账号");
        }
        u.setStatus(status);
        userMapper.updateById(u);
        logService.log("系统管理", status == 0 ? "停用用户" : "启用用户", "USER" + id, u.getUsername(), null, null);
    }

    // ---------------- 角色维护 ----------------

    @Transactional
    public Long saveRole(Long id, Reqs.SysRole req) {
        SysRole same = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, req.roleCode()).last("limit 1"));
        if (same != null && !same.getId().equals(id)) {
            throw new BizException(4001, "角色编码 " + req.roleCode() + " 已存在");
        }
        SysRole r = id == null ? new SysRole() : roleMapper.selectById(id);
        if (r == null) {
            throw new BizException(4004, "角色不存在");
        }
        r.setRoleName(req.roleName());
        r.setRoleCode(req.roleCode());
        r.setDataScope(req.dataScope());
        r.setStatus(req.status() == null ? 1 : req.status());
        r.setRemark(req.remark());
        if (id == null) {
            roleMapper.insert(r);
        } else {
            roleMapper.updateById(r);
        }
        logService.log("系统管理", id == null ? "新增角色" : "修改角色", "ROLE" + r.getId(),
                req.roleName() + " / " + req.roleCode(), null, null);
        return r.getId();
    }

    /** 删除角色：仍有用户绑定则拒绝，避免用户失去权限变成空壳账号 */
    @Transactional
    public void deleteRole(Long id) {
        long used = userRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getRoleId, id));
        if (used > 0) {
            throw new BizException(4005, "该角色下仍有 " + used + " 个用户，请先调整用户角色");
        }
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, id));
        roleMapper.deleteById(id);
        logService.log("系统管理", "删除角色", "ROLE" + id, "删除角色及其菜单授权", null, null);
    }

    // ---------------- 菜单维护 ----------------

    public Long saveMenu(Long id, Reqs.SysMenu req) {
        SysMenu m = id == null ? new SysMenu() : menuMapper.selectById(id);
        if (m == null) {
            throw new BizException(4004, "菜单不存在");
        }
        if (id != null && id.equals(req.parentId())) {
            throw new BizException(4006, "上级菜单不能是自己");
        }
        m.setParentId(req.parentId());
        m.setMenuName(req.menuName());
        m.setPath(req.path());
        m.setComponent(req.component());
        m.setPerms(req.perms());
        m.setType(req.type());
        m.setIcon(req.icon());
        m.setSortNo(req.sortNo() == null ? 99 : req.sortNo());
        m.setVisible(req.visible() == null ? 1 : req.visible());
        m.setStatus(req.status() == null ? 1 : req.status());
        if (id == null) {
            menuMapper.insert(m);
        } else {
            menuMapper.updateById(m);
        }
        logService.log("系统管理", id == null ? "新增菜单" : "修改菜单", "MENU" + m.getId(), req.menuName(), null, null);
        return m.getId();
    }

    /** 删除菜单：有子菜单则拒绝；同时清掉角色授权里对它的引用 */
    @Transactional
    public void deleteMenu(Long id) {
        long children = menuMapper.selectCount(new LambdaQueryWrapper<SysMenu>().eq(SysMenu::getParentId, id));
        if (children > 0) {
            throw new BizException(4005, "该菜单下还有 " + children + " 个子菜单，请先删除子菜单");
        }
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getMenuId, id));
        menuMapper.deleteById(id);
        logService.log("系统管理", "删除菜单", "MENU" + id, "删除菜单及角色授权", null, null);
    }

    public void toggleMenuVisible(Long id, Integer visible) {
        SysMenu m = menuMapper.selectById(id);
        if (m == null) {
            throw new BizException(4004, "菜单不存在");
        }
        m.setVisible(visible);
        menuMapper.updateById(m);
        logService.log("系统管理", visible == 0 ? "隐藏菜单" : "显示菜单", "MENU" + id, m.getMenuName(), null, null);
    }

    // ---------------- 字典维护 ----------------

    public List<SysDictType> dictTypes() {
        return dictTypeMapper.selectList(new LambdaQueryWrapper<SysDictType>().orderByAsc(SysDictType::getId));
    }

    public List<SysDictData> dictDataList(String dictType) {
        return dictDataMapper.selectList(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictType, dictType).orderByAsc(SysDictData::getSortNo));
    }

    public Long saveDictType(Long id, Reqs.DictType req) {
        SysDictType t = id == null ? new SysDictType() : dictTypeMapper.selectById(id);
        if (t == null) {
            throw new BizException(4004, "字典类型不存在");
        }
        SysDictType same = dictTypeMapper.selectOne(new LambdaQueryWrapper<SysDictType>()
                .eq(SysDictType::getDictType, req.dictType()).last("limit 1"));
        if (same != null && !same.getId().equals(id)) {
            throw new BizException(4001, "字典编码 " + req.dictType() + " 已存在");
        }
        t.setDictName(req.dictName());
        t.setDictType(req.dictType());
        t.setStatus(req.status() == null ? 1 : req.status());
        t.setRemark(req.remark());
        if (id == null) {
            dictTypeMapper.insert(t);
        } else {
            dictTypeMapper.updateById(t);
        }
        logService.log("系统管理", id == null ? "新增字典" : "修改字典", req.dictType(), req.dictName(), null, null);
        return t.getId();
    }

    @Transactional
    public void deleteDictType(Long id) {
        SysDictType t = dictTypeMapper.selectById(id);
        if (t == null) {
            throw new BizException(4004, "字典类型不存在");
        }
        long used = dictDataMapper.selectCount(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictType, t.getDictType()));
        if (used > 0) {
            throw new BizException(4005, "该字典下还有 " + used + " 条数据，请先删除字典数据");
        }
        dictTypeMapper.deleteById(id);
        logService.log("系统管理", "删除字典", t.getDictType(), t.getDictName(), null, null);
    }

    public Long saveDictData(Long id, Reqs.DictData req) {
        SysDictData d = id == null ? new SysDictData() : dictDataMapper.selectById(id);
        if (d == null) {
            throw new BizException(4004, "字典数据不存在");
        }
        SysDictData same = dictDataMapper.selectOne(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictType, req.dictType()).eq(SysDictData::getDictCode, req.dictCode())
                .last("limit 1"));
        if (same != null && !same.getId().equals(id)) {
            throw new BizException(4001, "同一字典下编码 " + req.dictCode() + " 已存在");
        }
        d.setDictType(req.dictType());
        d.setDictLabel(req.dictLabel());
        d.setDictCode(req.dictCode());
        d.setSortNo(req.sortNo() == null ? 99 : req.sortNo());
        d.setStatus(req.status() == null ? 1 : req.status());
        d.setRemark(req.remark());
        if (id == null) {
            dictDataMapper.insert(d);
        } else {
            dictDataMapper.updateById(d);
        }
        logService.log("系统管理", id == null ? "新增字典项" : "修改字典项", req.dictType(), req.dictLabel(), null, null);
        return d.getId();
    }

    public void deleteDictData(Long id) {
        SysDictData d = dictDataMapper.selectById(id);
        if (d == null) {
            throw new BizException(4004, "字典数据不存在");
        }
        dictDataMapper.deleteById(id);
        logService.log("系统管理", "删除字典项", d.getDictType(), d.getDictLabel(), null, null);
    }

    // ---------------- 公告与日志 ----------------

    public List<SysNotice> notices() {
        return noticeMapper.selectList(new LambdaQueryWrapper<SysNotice>().orderByDesc(SysNotice::getPublishTime));
    }

    public Long saveNotice(Long id, Reqs.Notice req) {
        SysNotice n = id == null ? new SysNotice() : noticeMapper.selectById(id);
        if (n == null) {
            throw new BizException(4004, "公告不存在");
        }
        n.setTitle(req.title());
        n.setContent(req.content());
        n.setStatus(req.status() == null ? 1 : req.status());
        if (id == null) {
            n.setPublishTime(java.time.LocalDateTime.now());
            n.setCreateBy(UserContext.get() == null ? null : UserContext.get().userId());
            noticeMapper.insert(n);
        } else {
            noticeMapper.updateById(n);
        }
        logService.log("系统管理", id == null ? "发布公告" : "修改公告", "NOTICE" + n.getId(), req.title(), null, null);
        return n.getId();
    }

    public void deleteNotice(Long id) {
        noticeMapper.deleteById(id);
        logService.log("系统管理", "删除公告", "NOTICE" + id, "删除公告", null, null);
    }

    public PageResult<SysOperLog> logPage(long page, long size, String module, String keyword) {
        return logService.page(page, size, module, keyword);
    }
}
