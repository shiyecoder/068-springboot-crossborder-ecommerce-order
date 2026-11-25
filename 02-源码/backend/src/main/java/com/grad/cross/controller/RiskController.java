package com.grad.cross.controller;

import com.grad.cross.common.PageResult;
import com.grad.cross.common.R;
import com.grad.cross.dto.Reqs;
import com.grad.cross.entity.RiskCorrection;
import com.grad.cross.entity.RiskRule;
import com.grad.cross.service.RiskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 创新点：汇率波动与物流时效影响评分。
 * 规则配置 / 评分计算与留痕 / 人工修正 / 效果对比 四组接口。
 */
@RestController
@RequestMapping("/api/risk")
@RequiredArgsConstructor
public class RiskController {

    private final RiskService riskService;

    /** 规则当前版本 + 历史版本 */
    @GetMapping("/rule")
    public R<Map<String, Object>> rule() {
        return R.ok(riskService.ruleInfo());
    }

    /** 发布新版本规则，返回版本号 */
    @PostMapping("/rule")
    public R<String> saveRule(@Valid @RequestBody Reqs.Rule req) {
        return R.ok(riskService.saveRule(req));
    }

    /** 计算单个订单风险分；persist=true 时落快照留痕 */
    @GetMapping("/score/{orderId}")
    public R<Map<String, Object>> score(@PathVariable Long orderId,
                                        @RequestParam(defaultValue = "true") boolean persist) {
        return R.ok(riskService.score(orderId, persist));
    }

    /** 评分快照分页（留痕查询） */
    @GetMapping("/snapshot/page")
    public R<PageResult<Map<String, Object>>> snapshotPage(@RequestParam(defaultValue = "1") long page,
                                                           @RequestParam(defaultValue = "10") long size,
                                                           @RequestParam(required = false) String level,
                                                           @RequestParam(required = false) String keyword) {
        return R.ok(riskService.snapshotPage(page, size, level, keyword));
    }

    /** 某订单的人工修正记录（不覆盖原快照） */
    @GetMapping("/corrections/{orderId}")
    public R<List<RiskCorrection>> corrections(@PathVariable Long orderId) {
        return R.ok(riskService.corrections(orderId));
    }

    /** 人工修正评分，必须填原因 */
    @PostMapping("/correct/{orderId}")
    public R<Void> correct(@PathVariable Long orderId, @Valid @RequestBody Reqs.Correct req) {
        riskService.correct(orderId, req);
        return R.ok();
    }

    /** 效果对比：修正前后等级变化率 */
    @GetMapping("/effect")
    public R<Map<String, Object>> effect() {
        return R.ok(riskService.effect());
    }
}
