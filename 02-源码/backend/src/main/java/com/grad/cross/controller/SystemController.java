package com.grad.cross.controller;

import com.grad.cross.common.PageResult;
import com.grad.cross.common.R;
import com.grad.cross.dto.Reqs;
import com.grad.cross.entity.*;
import com.grad.cross.service.SystemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 系统管理：用户、角色、菜单、字典、公告、操作日志 */
@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class SystemController {

    private final SystemService systemService;

    // ---------------- 用户 ----------------

    @GetMapping("/user/page")
    public R<PageResult<Map<String, Object>>> userPage(@RequestParam(defaultValue = "1") long page,
                                                       @RequestParam(defaultValue = "10") long size,
                                                       @RequestParam(required = false) String keyword,
                                                       @RequestParam(required = false) Long roleId,
                                                       @RequestParam(required = false) Integer status) {
        return R.ok(systemService.userPage(page, size, keyword, roleId, status));
    }

    @PostMapping("/user")
    public R<Long> createUser(@Valid @RequestBody Reqs.SysUser req) {
        return R.ok(systemService.saveUser(null, req));
    }

    @PutMapping("/user/{id}")
    public R<Long> updateUser(@PathVariable Long id, @Valid @RequestBody Reqs.SysUser req) {
        return R.ok(systemService.saveUser(id, req));
    }

    @DeleteMapping("/user/{id}")
    public R<Void> deleteUser(@PathVariable Long id) {
        systemService.deleteUser(id);
        return R.ok();
    }

    @PostMapping("/user/{id}/reset-password")
    public R<Void> resetPassword(@PathVariable Long id) {
        systemService.resetPassword(id);
        return R.ok();
    }

    @PostMapping("/user/{id}/status")
    public R<Void> toggleUser(@PathVariable Long id, @Valid @RequestBody Reqs.Status req) {
        systemService.toggleUser(id, req.status());
        return R.ok();
    }

    // ---------------- 角色 ----------------

    @GetMapping("/role")
    public R<List<Map<String, Object>>> roles() {
        return R.ok(systemService.roles());
    }

    @PostMapping("/role")
    public R<Long> createRole(@Valid @RequestBody Reqs.SysRole req) {
        return R.ok(systemService.saveRole(null, req));
    }

    @PutMapping("/role/{id}")
    public R<Long> updateRole(@PathVariable Long id, @Valid @RequestBody Reqs.SysRole req) {
        return R.ok(systemService.saveRole(id, req));
    }

    @DeleteMapping("/role/{id}")
    public R<Void> deleteRole(@PathVariable Long id) {
        systemService.deleteRole(id);
        return R.ok();
    }

    @GetMapping("/role/{id}/menus")
    public R<List<Long>> roleMenus(@PathVariable Long id) {
        return R.ok(systemService.roleMenuIds(id));
    }

    @PostMapping("/role/{id}/menus")
    public R<Void> assignMenus(@PathVariable Long id, @RequestBody List<Long> menuIds) {
        systemService.assignMenus(id, menuIds == null ? List.of() : menuIds);
        return R.ok();
    }

    // ---------------- 菜单 ----------------

    @GetMapping("/menu/tree")
    public R<List<Map<String, Object>>> menuTree() {
        return R.ok(systemService.menuTree());
    }

    @PostMapping("/menu")
    public R<Long> createMenu(@Valid @RequestBody Reqs.SysMenu req) {
        return R.ok(systemService.saveMenu(null, req));
    }

    @PutMapping("/menu/{id}")
    public R<Long> updateMenu(@PathVariable Long id, @Valid @RequestBody Reqs.SysMenu req) {
        return R.ok(systemService.saveMenu(id, req));
    }

    @DeleteMapping("/menu/{id}")
    public R<Void> deleteMenu(@PathVariable Long id) {
        systemService.deleteMenu(id);
        return R.ok();
    }

    @PostMapping("/menu/{id}/visible")
    public R<Void> toggleVisible(@PathVariable Long id, @Valid @RequestBody Reqs.Status req) {
        systemService.toggleMenuVisible(id, req.status() == 0 ? 0 : 1);
        return R.ok();
    }

    // ---------------- 字典 ----------------

    @GetMapping("/dict/type")
    public R<List<SysDictType>> dictTypes() {
        return R.ok(systemService.dictTypes());
    }

    @PostMapping("/dict/type")
    public R<Long> createDictType(@Valid @RequestBody Reqs.DictType req) {
        return R.ok(systemService.saveDictType(null, req));
    }

    @PutMapping("/dict/type/{id}")
    public R<Long> updateDictType(@PathVariable Long id, @Valid @RequestBody Reqs.DictType req) {
        return R.ok(systemService.saveDictType(id, req));
    }

    @DeleteMapping("/dict/type/{id}")
    public R<Void> deleteDictType(@PathVariable Long id) {
        systemService.deleteDictType(id);
        return R.ok();
    }

    @GetMapping("/dict/data/{dictType}")
    public R<List<SysDictData>> dictData(@PathVariable String dictType) {
        return R.ok(systemService.dictDataList(dictType));
    }

    @PostMapping("/dict/data")
    public R<Long> createDictData(@Valid @RequestBody Reqs.DictData req) {
        return R.ok(systemService.saveDictData(null, req));
    }

    @PutMapping("/dict/data/{id}")
    public R<Long> updateDictData(@PathVariable Long id, @Valid @RequestBody Reqs.DictData req) {
        return R.ok(systemService.saveDictData(id, req));
    }

    @DeleteMapping("/dict/data/{id}")
    public R<Void> deleteDictData(@PathVariable Long id) {
        systemService.deleteDictData(id);
        return R.ok();
    }

    // ---------------- 公告与日志 ----------------

    @GetMapping("/notice")
    public R<List<SysNotice>> notices() {
        return R.ok(systemService.notices());
    }

    @PostMapping("/notice")
    public R<Long> createNotice(@Valid @RequestBody Reqs.Notice req) {
        return R.ok(systemService.saveNotice(null, req));
    }

    @PutMapping("/notice/{id}")
    public R<Long> updateNotice(@PathVariable Long id, @Valid @RequestBody Reqs.Notice req) {
        return R.ok(systemService.saveNotice(id, req));
    }

    @DeleteMapping("/notice/{id}")
    public R<Void> deleteNotice(@PathVariable Long id) {
        systemService.deleteNotice(id);
        return R.ok();
    }

    @GetMapping("/log/page")
    public R<PageResult<SysOperLog>> logPage(@RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10") long size,
                                             @RequestParam(required = false) String module,
                                             @RequestParam(required = false) String keyword) {
        return R.ok(systemService.logPage(page, size, module, keyword));
    }
}
