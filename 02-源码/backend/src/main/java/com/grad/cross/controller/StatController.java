package com.grad.cross.controller;

import com.grad.cross.common.R;
import com.grad.cross.service.StatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 经营分析：工作台与统计页共用一套指标口径 */
@RestController
@RequestMapping("/api/stat")
@RequiredArgsConstructor
public class StatController {

    private final StatService statService;

    /** days 为统计周期（7/30/90），返回 KPI 与六组图表数据 */
    @GetMapping("/dashboard")
    public R<Map<String, Object>> dashboard(@RequestParam(defaultValue = "30") int days) {
        return R.ok(statService.dashboard(days));
    }
}
