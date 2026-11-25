package com.grad.cross.controller;

import com.grad.cross.common.PageResult;
import com.grad.cross.common.R;
import com.grad.cross.dto.Reqs;
import com.grad.cross.service.FulfilService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 履约域：物流节点、退件 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FulfilController {

    private final FulfilService fulfilService;

    @GetMapping("/logistics-track/page")
    public R<PageResult<Map<String, Object>>> trackPage(@RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "10") long size,
                                                        @RequestParam(required = false) Long orderId,
                                                        @RequestParam(required = false) String nodeType) {
        return R.ok(fulfilService.trackPage(page, size, orderId, nodeType));
    }

    @GetMapping("/logistics-track/timeline/{orderId}")
    public R<List<Map<String, Object>>> timeline(@PathVariable Long orderId) {
        return R.ok(fulfilService.timeline(orderId));
    }

    @GetMapping("/logistics-track/standard-days")
    public R<Map<String, Integer>> standardDays() {
        return R.ok(fulfilService.standardDays());
    }

    @PostMapping("/logistics-track")
    public R<Long> addTrack(@Valid @RequestBody Reqs.Track req) {
        return R.ok(fulfilService.addTrack(req));
    }

    @GetMapping("/return-package/page")
    public R<PageResult<Map<String, Object>>> returnPage(@RequestParam(defaultValue = "1") long page,
                                                         @RequestParam(defaultValue = "10") long size,
                                                         @RequestParam(required = false) String status,
                                                         @RequestParam(required = false) String reason) {
        return R.ok(fulfilService.returnPage(page, size, status, reason));
    }

    @PostMapping("/return-package")
    public R<Long> createReturn(@Valid @RequestBody Reqs.ReturnPkg req) {
        return R.ok(fulfilService.createReturn(req));
    }

    @PostMapping("/return-package/{id}/confirm")
    public R<Void> confirm(@PathVariable Long id, @Valid @RequestBody Reqs.Confirm req) {
        fulfilService.confirmReturn(id, req);
        return R.ok();
    }

    @PostMapping("/return-package/{id}/handle")
    public R<Void> handle(@PathVariable Long id, @Valid @RequestBody Reqs.Handle req) {
        fulfilService.handleReturn(id, req);
        return R.ok();
    }
}
