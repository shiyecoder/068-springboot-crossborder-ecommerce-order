package com.grad.cross.controller;

import com.grad.cross.common.PageResult;
import com.grad.cross.common.R;
import com.grad.cross.dto.Reqs;
import com.grad.cross.entity.CrossSku;
import com.grad.cross.entity.OverseaWarehouse;
import com.grad.cross.service.CatalogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 商品 SKU、海外仓、库存与补货（需求 7.2 对应接口） */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalogService;

    @GetMapping("/cross-sku/page")
    public R<PageResult<Map<String, Object>>> skuPage(@RequestParam(defaultValue = "1") long page,
                                                      @RequestParam(defaultValue = "10") long size,
                                                      @RequestParam(required = false) String keyword,
                                                      @RequestParam(required = false) String categoryCode,
                                                      @RequestParam(required = false) Integer status) {
        return R.ok(catalogService.skuPage(page, size, keyword, categoryCode, status));
    }

    @GetMapping("/cross-sku/{id}")
    public R<Map<String, Object>> skuDetail(@PathVariable Long id) {
        return R.ok(catalogService.skuDetail(id));
    }

    @PostMapping("/cross-sku")
    public R<Long> createSku(@Valid @RequestBody Reqs.Sku req) {
        return R.ok(catalogService.saveSku(req, null));
    }

    @PutMapping("/cross-sku/{id}")
    public R<Long> updateSku(@PathVariable Long id, @Valid @RequestBody Reqs.Sku req) {
        return R.ok(catalogService.saveSku(req, id));
    }

    @DeleteMapping("/cross-sku/{id}")
    public R<Void> deleteSku(@PathVariable Long id) {
        catalogService.deleteSku(id);
        return R.ok();
    }

    @GetMapping("/cross-sku/options")
    public R<List<CrossSku>> skuOptions() {
        return R.ok(catalogService.allSkus());
    }

    @GetMapping("/oversea-warehouse/page")
    public R<PageResult<OverseaWarehouse>> whPage(@RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "10") long size,
                                                  @RequestParam(required = false) String country,
                                                  @RequestParam(required = false) String keyword) {
        return R.ok(catalogService.whPage(page, size, country, keyword));
    }

    @GetMapping("/oversea-warehouse/options")
    public R<List<OverseaWarehouse>> whOptions() {
        return R.ok(catalogService.allWarehouses());
    }

    @PostMapping("/oversea-warehouse")
    public R<Long> createWh(@Valid @RequestBody Reqs.Warehouse req) {
        return R.ok(catalogService.saveWarehouse(req, null));
    }

    @PutMapping("/oversea-warehouse/{id}")
    public R<Long> updateWh(@PathVariable Long id, @Valid @RequestBody Reqs.Warehouse req) {
        return R.ok(catalogService.saveWarehouse(req, id));
    }

    @GetMapping("/warehouse-stock/page")
    public R<PageResult<Map<String, Object>>> stockPage(@RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "10") long size,
                                                        @RequestParam(required = false) Long warehouseId,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) Integer lowOnly) {
        return R.ok(catalogService.stockPage(page, size, warehouseId, keyword, lowOnly));
    }

    @GetMapping("/warehouse-stock/summary")
    public R<Map<String, Object>> stockSummary() {
        return R.ok(catalogService.stockSummary());
    }

    @PostMapping("/warehouse-stock/{id}/replenish")
    public R<String> replenish(@PathVariable Long id, @Valid @RequestBody Reqs.Replenish req) {
        return R.ok(catalogService.applyReplenish(id, req));
    }

    @GetMapping("/replenish/page")
    public R<PageResult<Map<String, Object>>> replenishPage(@RequestParam(defaultValue = "1") long page,
                                                            @RequestParam(defaultValue = "10") long size,
                                                            @RequestParam(required = false) String status) {
        return R.ok(catalogService.replenishPage(page, size, status));
    }

    @PostMapping("/replenish/{id}/arrive")
    public R<Void> arrive(@PathVariable Long id, @Valid @RequestBody Reqs.Arrive req) {
        catalogService.confirmArrive(id, req);
        return R.ok();
    }
}
