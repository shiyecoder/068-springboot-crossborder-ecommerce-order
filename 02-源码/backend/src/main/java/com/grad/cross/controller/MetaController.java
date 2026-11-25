package com.grad.cross.controller;

import com.grad.cross.common.PageResult;
import com.grad.cross.common.R;
import com.grad.cross.entity.SysDictData;
import com.grad.cross.entity.SysDictType;
import com.grad.cross.entity.SysMessage;
import com.grad.cross.entity.SysNotice;
import com.grad.cross.service.MetaService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 字典、公告、站内消息 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MetaController {

    private final MetaService metaService;

    @GetMapping("/meta/dicts")
    public R<Map<String, List<Map<String, Object>>>> dicts() {
        return R.ok(metaService.allDicts());
    }

    @GetMapping("/meta/dict-types")
    public R<List<SysDictType>> dictTypes() {
        return R.ok(metaService.dictTypes());
    }

    @GetMapping("/meta/dict/{type}")
    public R<List<SysDictData>> dictData(@PathVariable String type) {
        return R.ok(metaService.dictData(type));
    }

    @GetMapping("/meta/notices")
    public R<List<SysNotice>> notices() {
        return R.ok(metaService.notices());
    }

    @GetMapping("/system/message/page")
    public R<PageResult<SysMessage>> messages(@RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10") long size,
                                             @RequestParam(required = false) Integer readFlag) {
        return R.ok(metaService.myMessages(page, size, readFlag));
    }

    @GetMapping("/system/message/unread")
    public R<Long> unread() {
        return R.ok(metaService.unreadCount());
    }

    @PostMapping("/system/message/{id}/read")
    public R<Void> read(@PathVariable Long id) {
        metaService.readMessage(id);
        return R.ok();
    }

    @PostMapping("/system/message/read-all")
    public R<Void> readAll() {
        metaService.readAll();
        return R.ok();
    }
}
