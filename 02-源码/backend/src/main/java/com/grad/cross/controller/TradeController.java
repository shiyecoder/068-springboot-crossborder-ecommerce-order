package com.grad.cross.controller;

import com.grad.cross.common.PageResult;
import com.grad.cross.common.R;
import com.grad.cross.dto.Reqs;
import com.grad.cross.service.TradeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 跨境订单、报关单、汇率 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class TradeController {

    private final TradeService tradeService;

    @GetMapping("/cross-order/page")
    public R<PageResult<Map<String, Object>>> orderPage(@RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "10") long size,
                                                        @RequestParam(required = false) String status,
                                                        @RequestParam(required = false) String destCountry,
                                                        @RequestParam(required = false) String keyword) {
        return R.ok(tradeService.orderPage(page, size, status, destCountry, keyword));
    }

    @GetMapping("/cross-order/{id}")
    public R<Map<String, Object>> orderDetail(@PathVariable Long id) {
        return R.ok(tradeService.orderDetail(id));
    }

    @PostMapping("/cross-order")
    public R<Map<String, Object>> createOrder(@Valid @RequestBody Reqs.Order req) {
        return R.ok(tradeService.createOrder(req));
    }

    @PostMapping("/cross-order/{id}/audit")
    public R<Void> audit(@PathVariable Long id, @RequestBody Reqs.Audit req) {
        tradeService.audit(id, req);
        return R.ok();
    }

    @PostMapping("/cross-order/{id}/confirm-risk")
    public R<Void> confirmRisk(@PathVariable Long id, @Valid @RequestBody Reqs.Reason req) {
        tradeService.confirmRisk(id, req);
        return R.ok();
    }

    @GetMapping("/customs-declaration/page")
    public R<PageResult<Map<String, Object>>> declPage(@RequestParam(defaultValue = "1") long page,
                                                       @RequestParam(defaultValue = "10") long size,
                                                       @RequestParam(required = false) String status,
                                                       @RequestParam(required = false) String declType) {
        return R.ok(tradeService.declPage(page, size, status, declType));
    }

    @GetMapping("/customs-declaration/{id}")
    public R<Map<String, Object>> declDetail(@PathVariable Long id) {
        return R.ok(tradeService.declDetail(id));
    }

    @PostMapping("/customs-declaration")
    public R<Long> createDecl(@Valid @RequestBody Reqs.Customs req) {
        return R.ok(tradeService.createDecl(req));
    }

    @PostMapping("/customs-declaration/{id}/declare")
    public R<Void> declare(@PathVariable Long id,
                           @RequestParam(defaultValue = "false") boolean inspect) {
        tradeService.declare(id, inspect);
        return R.ok();
    }

    @PostMapping("/customs-declaration/{id}/release")
    public R<Void> release(@PathVariable Long id, @RequestBody(required = false) Reqs.Release req) {
        tradeService.release(id, req);
        return R.ok();
    }

    @PostMapping("/customs-declaration/{id}/void")
    public R<Void> voidDecl(@PathVariable Long id, @Valid @RequestBody Reqs.Reason req) {
        tradeService.voidDecl(id, req);
        return R.ok();
    }

    @GetMapping("/exchange-rate/page")
    public R<PageResult<Map<String, Object>>> ratePage(@RequestParam(defaultValue = "1") long page,
                                                       @RequestParam(defaultValue = "10") long size,
                                                       @RequestParam(required = false) String pair,
                                                       @RequestParam(required = false) Integer status) {
        return R.ok(tradeService.ratePage(page, size, pair, status));
    }

    @GetMapping("/exchange-rate/trend")
    public R<List<Map<String, Object>>> trend(@RequestParam(defaultValue = "USD/CNY") String pair) {
        return R.ok(tradeService.rateTrend(pair));
    }

    @PostMapping("/exchange-rate")
    public R<Long> publishRate(@Valid @RequestBody Reqs.Rate req) {
        return R.ok(tradeService.publishRate(req));
    }
}
