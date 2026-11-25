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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 商品与库存域：多语言 SKU、海外仓、库存、补货申请。
 *
 * 关键规则（需求 5.1 / 5.2）：
 * 1. 英文品名只允许字母数字与空格；海关编码必须是 10 位数字且在编码字典中存在；
 * 2. 含锂电的 SKU 必须勾选特殊航线，否则禁止上架；
 * 3. 可售 = 在库 - 锁定，下单锁库、出库扣减；在途不计入可售；
 * 4. 同一 SKU 同一仓库只允许一条进行中的补货申请。
 */
@Service
@RequiredArgsConstructor
public class CatalogService {

    private static final Pattern EN = Pattern.compile("^[A-Za-z0-9 ]+$");
    private static final Pattern HS = Pattern.compile("^\\d{10}$");

    private final CrossSkuMapper skuMapper;
    private final OverseaWarehouseMapper whMapper;
    private final WarehouseStockMapper stockMapper;
    private final ReplenishApplyMapper replenishMapper;
    private final CrossOrderMapper orderMapper;
    private final MetaService metaService;
    private final LogService logService;

    // ---------------- SKU ----------------
    public PageResult<Map<String, Object>> skuPage(long page, long size, String keyword, String category,
                                                   Integer status) {
        LambdaQueryWrapper<CrossSku> w = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            w.and(q -> q.like(CrossSku::getSkuNo, keyword).or().like(CrossSku::getNameCn, keyword)
                    .or().like(CrossSku::getNameEn, keyword));
        }
        if (category != null && !category.isBlank()) {
            w.eq(CrossSku::getCategoryCode, category);
        }
        if (status != null) {
            w.eq(CrossSku::getStatus, status);
        }
        w.orderByDesc(CrossSku::getCreateTime);
        long total = skuMapper.selectCount(w);
        List<CrossSku> rows = skuMapper.selectList(w.last("limit " + size + " offset " + (page - 1) * size));
        return PageResult.of(total, page, size, rows.stream().map(this::skuView).collect(Collectors.toList()));
    }

    private Map<String, Object> skuView(CrossSku s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("skuNo", s.getSkuNo());
        m.put("nameCn", s.getNameCn());
        m.put("nameEn", s.getNameEn());
        m.put("hsCode", s.getHsCode());
        m.put("categoryCode", s.getCategoryCode());
        m.put("declarePrice", s.getDeclarePrice());
        m.put("salePrice", s.getSalePrice());
        m.put("weightGram", s.getWeightGram());
        m.put("batteryType", s.getBatteryType());
        m.put("specialRoute", s.getSpecialRoute());
        m.put("status", s.getStatus());
        m.put("coverUrl", s.getCoverUrl());
        m.put("createTime", s.getCreateTime());
        m.put("updateTime", s.getUpdateTime());
        return m;
    }

    public Map<String, Object> skuDetail(Long id) {
        CrossSku s = skuMapper.selectById(id);
        if (s == null) {
            throw new BizException(4000, "SKU 不存在");
        }
        Map<String, Object> m = skuView(s);
        // 库存分布：各仓可售，前端详情页展示
        List<WarehouseStock> stocks = stockMapper.selectList(new LambdaQueryWrapper<WarehouseStock>()
                .eq(WarehouseStock::getSkuId, id));
        List<Map<String, Object>> dist = new ArrayList<>();
        for (WarehouseStock st : stocks) {
            OverseaWarehouse wh = whMapper.selectById(st.getWarehouseId());
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("warehouseId", st.getWarehouseId());
            d.put("warehouseName", wh == null ? "-" : wh.getName());
            d.put("country", wh == null ? "-" : wh.getCountryCode());
            d.put("onhand", st.getOnhandQty());
            d.put("locked", st.getLockedQty());
            d.put("available", st.getOnhandQty() - st.getLockedQty());
            d.put("safeQty", st.getSafeQty());
            dist.add(d);
        }
        m.put("stockDistribution", dist);
        m.put("languageTitles", List.of(
                Map.of("lang", "zh-CN", "title", s.getNameCn(), "primary", true),
                Map.of("lang", "en-US", "title", s.getNameEn(), "primary", false)));
        return m;
    }

    public Long saveSku(Reqs.Sku req, Long id) {
        validateSku(req);
        CrossSku s = id == null ? new CrossSku() : skuMapper.selectById(id);
        if (s == null) {
            throw new BizException(4000, "SKU 不存在");
        }
        if (id == null) {
            s.setSkuNo("CB" + req.categoryCode() + String.format("%05d",
                    skuMapper.selectCount(null) + 1));
            s.setCreateBy(UserContext.get().userId());
            s.setCreateTime(LocalDateTime.now());
        } else {
            // 停用前校验是否存在待报关/清关中订单（需求 5.1）
            if (req.status() != null && req.status() == 0) {
                long busy = countBusyOrders();
                if (busy > 0) {
                    throw new BizException(4000, "该商品仍有 " + busy + " 笔待报关/清关中订单，请先处理后再停用");
                }
            }
        }
        s.setNameCn(req.nameCn().trim());
        s.setNameEn(req.nameEn().trim());
        s.setHsCode(req.hsCode());
        s.setCategoryCode(req.categoryCode());
        s.setDeclarePrice(req.declarePrice());
        s.setSalePrice(req.salePrice());
        s.setWeightGram(req.weightGram());
        s.setBatteryType(req.batteryType() == null ? "无电池" : req.batteryType());
        s.setSpecialRoute(req.specialRoute() == null ? 0 : req.specialRoute());
        s.setStatus(req.status() == null ? 2 : req.status());
        s.setCoverUrl(req.coverUrl() == null || req.coverUrl().isBlank()
                ? "/uploads/seed/sku/01.jpg" : req.coverUrl());
        s.setUpdateBy(UserContext.get().userId());
        s.setUpdateTime(LocalDateTime.now());
        if (id == null) {
            skuMapper.insert(s);
        } else {
            skuMapper.updateById(s);
        }
        logService.log("商品管理", id == null ? "新增" : "修改", s.getSkuNo(),
                "保存 SKU：" + s.getNameCn() + "，状态=" + s.getStatus(), null, null);
        return s.getId();
    }

    /**
     * 停用校验：订单未拆商品明细，按「在途订单」判断，存在待报关/清关中订单时拒绝停用。
     * 需求 5.1 的目的是避免报关单引用失效编码，这里取更严格的判据。
     */
    private long countBusyOrders() {
        return orderMapper.selectCount(new LambdaQueryWrapper<CrossOrder>()
                .in(CrossOrder::getStatus, "待报关", "清关中"));
    }

    private void validateSku(Reqs.Sku req) {
        if (!EN.matcher(req.nameEn().trim()).matches()) {
            throw new BizException(4000, "英文品名只允许字母、数字与空格");
        }
        if (!HS.matcher(req.hsCode()).matches()) {
            throw new BizException(4000, "海关编码必须是 10 位数字");
        }
        if (!metaService.dictContains("hs_code", req.hsCode())) {
            throw new BizException(4000, "海关编码 " + req.hsCode() + " 不在编码字典中，请先在字典管理维护");
        }
        if (req.declarePrice().compareTo(new BigDecimal("0.01")) < 0
                || req.declarePrice().compareTo(new BigDecimal("9999.99")) > 0) {
            throw new BizException(4000, "申报单价须在 0.01 至 9999.99 美元之间");
        }
        if (req.weightGram() < 1 || req.weightGram() > 30000) {
            throw new BizException(4000, "单件重量须在 1 至 30000 克之间");
        }
        boolean lithium = req.batteryType() != null && !"无电池".equals(req.batteryType());
        int sr = req.specialRoute() == null ? 0 : req.specialRoute();
        if (lithium && sr != 1) {
            throw new BizException(4000, "含锂电的 SKU 必须勾选特殊航线，否则禁止上架");
        }
    }

    public void deleteSku(Long id) {
        CrossSku s = skuMapper.selectById(id);
        if (s == null) {
            throw new BizException(4000, "SKU 不存在");
        }
        skuMapper.deleteById(id);
        logService.log("商品管理", "删除", s.getSkuNo(), "逻辑删除 SKU：" + s.getNameCn(), null, null);
    }

    // ---------------- 海外仓 ----------------
    public PageResult<OverseaWarehouse> whPage(long page, long size, String country, String keyword) {
        LambdaQueryWrapper<OverseaWarehouse> w = new LambdaQueryWrapper<>();
        if (country != null && !country.isBlank()) {
            w.eq(OverseaWarehouse::getCountryCode, country);
        }
        if (keyword != null && !keyword.isBlank()) {
            w.and(q -> q.like(OverseaWarehouse::getName, keyword).or()
                    .like(OverseaWarehouse::getWarehouseNo, keyword));
        }
        w.orderByAsc(OverseaWarehouse::getId);
        long total = whMapper.selectCount(w);
        return PageResult.of(total, page, size,
                whMapper.selectList(w.last("limit " + size + " offset " + (page - 1) * size)));
    }

    public Long saveWarehouse(Reqs.Warehouse req, Long id) {
        OverseaWarehouse wh = id == null ? new OverseaWarehouse() : whMapper.selectById(id);
        if (wh == null) {
            throw new BizException(4000, "海外仓不存在");
        }
        if (id == null) {
            wh.setWarehouseNo("WH" + req.countryCode() + String.format("%03d", whMapper.selectCount(null) + 1));
            wh.setCreateTime(LocalDateTime.now());
        }
        wh.setName(req.name());
        wh.setCountryCode(req.countryCode());
        wh.setCity(req.city());
        wh.setWarehouseType(req.warehouseType());
        wh.setAvailableVolume(req.availableVolume());
        BigDecimal used = req.usedVolume() == null ? BigDecimal.ZERO : req.usedVolume();
        if (used.compareTo(req.availableVolume()) > 0) {
            throw new BizException(4000, "已用库容不得大于可用库容");
        }
        wh.setUsedVolume(used);
        wh.setContactName(req.contactName());
        wh.setContactPhone(req.contactPhone());
        wh.setStatus(req.status() == null ? 1 : req.status());
        wh.setUpdateTime(LocalDateTime.now());
        if (id == null) {
            whMapper.insert(wh);
        } else {
            whMapper.updateById(wh);
        }
        logService.log("仓库管理", id == null ? "新增" : "修改", wh.getWarehouseNo(),
                "保存海外仓：" + wh.getName(), null, null);
        return wh.getId();
    }

    // ---------------- 库存 ----------------
    public PageResult<Map<String, Object>> stockPage(long page, long size, Long warehouseId,
                                                     String keyword, Integer lowOnly) {
        LambdaQueryWrapper<WarehouseStock> w = new LambdaQueryWrapper<>();
        if (warehouseId != null) {
            w.eq(WarehouseStock::getWarehouseId, warehouseId);
        }
        w.orderByAsc(WarehouseStock::getWarehouseId).orderByDesc(WarehouseStock::getOnhandQty);
        List<WarehouseStock> all = stockMapper.selectList(w);
        List<Map<String, Object>> views = new ArrayList<>();
        for (WarehouseStock st : all) {
            Map<String, Object> v = stockView(st);
            String kw = keyword == null ? "" : keyword.trim();
            if (!kw.isEmpty() && !String.valueOf(v.get("skuNo")).contains(kw)
                    && !String.valueOf(v.get("skuName")).contains(kw)) {
                continue;
            }
            int available = (int) v.get("available");
            if (lowOnly != null && lowOnly == 1 && available >= st.getSafeQty()) {
                continue;
            }
            views.add(v);
        }
        long total = views.size();
        int from = (int) Math.min((page - 1) * size, total);
        int to = (int) Math.min(from + size, total);
        return PageResult.of(total, page, size, views.subList(from, to));
    }

    private Map<String, Object> stockView(WarehouseStock st) {
        CrossSku sku = skuMapper.selectById(st.getSkuId());
        OverseaWarehouse wh = whMapper.selectById(st.getWarehouseId());
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", st.getId());
        v.put("stockNo", st.getStockNo());
        v.put("warehouseId", st.getWarehouseId());
        v.put("warehouseName", wh == null ? "-" : wh.getName());
        v.put("country", wh == null ? "-" : wh.getCountryCode());
        v.put("skuId", st.getSkuId());
        v.put("skuNo", sku == null ? "-" : sku.getSkuNo());
        v.put("skuName", sku == null ? "-" : sku.getNameCn());
        v.put("coverUrl", sku == null ? null : sku.getCoverUrl());
        v.put("onhand", st.getOnhandQty());
        v.put("locked", st.getLockedQty());
        v.put("transit", st.getTransitQty());
        v.put("safeQty", st.getSafeQty());
        v.put("available", st.getOnhandQty() - st.getLockedQty());
        v.put("lastSupplyDate", st.getLastSupplyDate());
        v.put("status", st.getStatus());
        return v;
    }

    /** 可售数量（全局），风险评分的库存分布因素会用到 */
    public int availableOf(Long warehouseId, Long skuId) {
        WarehouseStock st = stockMapper.selectOne(new LambdaQueryWrapper<WarehouseStock>()
                .eq(WarehouseStock::getWarehouseId, warehouseId).eq(WarehouseStock::getSkuId, skuId)
                .last("limit 1"));
        return st == null ? 0 : st.getOnhandQty() - st.getLockedQty();
    }

    public Map<String, Object> stockSummary() {
        List<WarehouseStock> all = stockMapper.selectList(null);
        int onhand = all.stream().mapToInt(WarehouseStock::getOnhandQty).sum();
        int locked = all.stream().mapToInt(WarehouseStock::getLockedQty).sum();
        int transit = all.stream().mapToInt(WarehouseStock::getTransitQty).sum();
        long low = all.stream().filter(s -> s.getOnhandQty() - s.getLockedQty() < s.getSafeQty()).count();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("onhand", onhand);
        m.put("locked", locked);
        m.put("transit", transit);
        m.put("lowCount", low);
        return m;
    }

    // ---------------- 补货 ----------------
    public PageResult<Map<String, Object>> replenishPage(long page, long size, String status) {
        LambdaQueryWrapper<ReplenishApply> w = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            w.eq(ReplenishApply::getStatus, status);
        }
        w.orderByDesc(ReplenishApply::getCreateTime);
        long total = replenishMapper.selectCount(w);
        List<ReplenishApply> rows = replenishMapper.selectList(w.last("limit " + size + " offset " + (page - 1) * size));
        List<Map<String, Object>> views = new ArrayList<>();
        for (ReplenishApply r : rows) {
            CrossSku sku = skuMapper.selectById(r.getSkuId());
            OverseaWarehouse wh = whMapper.selectById(r.getWarehouseId());
            Map<String, Object> v = new LinkedHashMap<>();
            v.put("id", r.getId());
            v.put("applyNo", r.getApplyNo());
            v.put("warehouseId", r.getWarehouseId());
            v.put("warehouseName", wh == null ? "-" : wh.getName());
            v.put("skuId", r.getSkuId());
            v.put("skuName", sku == null ? "-" : sku.getNameCn());
            v.put("qty", r.getQty());
            v.put("expectDate", r.getExpectDate());
            v.put("shipType", r.getShipType());
            v.put("status", r.getStatus());
            v.put("actualQty", r.getActualQty());
            v.put("diffReason", r.getDiffReason());
            v.put("applyName", r.getApplyName());
            v.put("createTime", r.getCreateTime());
            views.add(v);
        }
        return PageResult.of(total, page, size, views);
    }

    /** 提交补货：同仓同 SKU 只允许一条进行中；写入在途数量（不到仓不计入可售） */
    @Transactional
    public String applyReplenish(Long stockId, Reqs.Replenish req) {
        WarehouseStock st = stockMapper.selectById(stockId);
        if (st == null) {
            throw new BizException(4000, "库存记录不存在");
        }
        ReplenishApply exist = replenishMapper.selectOne(new LambdaQueryWrapper<ReplenishApply>()
                .eq(ReplenishApply::getWarehouseId, st.getWarehouseId())
                .eq(ReplenishApply::getSkuId, st.getSkuId())
                .in(ReplenishApply::getStatus, "待确认", "在途").last("limit 1"));
        if (exist != null) {
            throw new BizException(4009, "该 SKU 在该仓已有进行中申请单 " + exist.getApplyNo()
                    + "，预计到仓 " + exist.getExpectDate());
        }
        ReplenishApply r = new ReplenishApply();
        r.setApplyNo("BH" + LocalDate.now().toString().replace("-", "").substring(2)
                + String.format("%04d", replenishMapper.selectCount(null) + 1));
        r.setWarehouseId(st.getWarehouseId());
        r.setSkuId(st.getSkuId());
        r.setQty(req.qty());
        r.setExpectDate(LocalDate.parse(req.expectDate()));
        r.setShipType(req.shipType() == null ? "空运" : req.shipType());
        r.setStatus("待确认");
        r.setApplyBy(UserContext.get().userId());
        r.setApplyName(UserContext.realName());
        r.setCreateTime(LocalDateTime.now());
        replenishMapper.insert(r);
        st.setTransitQty(st.getTransitQty() + req.qty());
        st.setUpdateTime(LocalDateTime.now());
        stockMapper.updateById(st);
        logService.log("库存管理", "补货", r.getApplyNo(), "提交补货 " + req.qty() + " 件", null, null);
        return r.getApplyNo();
    }

    /** 到仓确认：差异超 5% 必须填说明，实收写入在库、扣减在途 */
    @Transactional
    public void confirmArrive(Long applyId, Reqs.Arrive req) {
        ReplenishApply r = replenishMapper.selectById(applyId);
        if (r == null) {
            throw new BizException(4000, "补货申请不存在");
        }
        if (!"待确认".equals(r.getStatus()) && !"在途".equals(r.getStatus())) {
            throw new BizException(4001, "当前状态不允许到仓确认");
        }
        int diff = req.actualQty() - r.getQty();
        double rate = r.getQty() == 0 ? 0 : Math.abs(diff) * 100.0 / r.getQty();
        if (rate > 5 && (req.reason() == null || req.reason().isBlank())) {
            throw new BizException(4000, "实收与申请数量差异 " + String.format("%.1f", rate)
                    + "%，超过 5%，请填写差异说明");
        }
        WarehouseStock st = stockMapper.selectOne(new LambdaQueryWrapper<WarehouseStock>()
                .eq(WarehouseStock::getWarehouseId, r.getWarehouseId())
                .eq(WarehouseStock::getSkuId, r.getSkuId()).last("limit 1"));
        if (st != null) {
            st.setOnhandQty(st.getOnhandQty() + req.actualQty());
            st.setTransitQty(Math.max(0, st.getTransitQty() - r.getQty()));
            st.setLastSupplyDate(LocalDate.now());
            st.setUpdateTime(LocalDateTime.now());
            stockMapper.updateById(st);
        }
        r.setActualQty(req.actualQty());
        r.setDiffReason(req.reason());
        r.setStatus(rate > 5 ? "差异复核" : "已到仓");
        r.setArriveTime(LocalDateTime.now());
        r.setUpdateTime(LocalDateTime.now());
        replenishMapper.updateById(r);
        logService.log("库存管理", "到仓确认", r.getApplyNo(),
                "实收 " + req.actualQty() + " 件，差异率 " + String.format("%.1f", rate) + "%", null, null);
    }

    public List<OverseaWarehouse> allWarehouses() {
        return whMapper.selectList(new LambdaQueryWrapper<OverseaWarehouse>()
                .eq(OverseaWarehouse::getStatus, 1).orderByAsc(OverseaWarehouse::getId));
    }

    public List<CrossSku> allSkus() {
        return skuMapper.selectList(new LambdaQueryWrapper<CrossSku>()
                .eq(CrossSku::getStatus, 1).orderByAsc(CrossSku::getId));
    }
}
