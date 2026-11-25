package com.grad.cross.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.grad.cross.entity.*;
import com.grad.cross.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 看板与统计。
 * 需求第 9 节：8 项核心指标 + 6 个图表，默认最近 30 天，支持 7/30/本季度切换。
 * 统计口径在返回体里一并说明（导出时也要带上口径与汇率基准时间）。
 */
@Service
@RequiredArgsConstructor
public class StatService {

    private final CrossSkuMapper skuMapper;
    private final CrossOrderMapper orderMapper;
    private final CustomsDeclarationMapper declMapper;
    private final ExchangeRateMapper rateMapper;
    private final ReturnPackageMapper returnMapper;
    private final LogisticsTrackMapper trackMapper;
    private final WarehouseStockMapper stockMapper;
    private final OverseaWarehouseMapper whMapper;

    public Map<String, Object> dashboard(int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        List<CrossOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<CrossOrder>()
                .ge(CrossOrder::getCreateTime, since));
        List<ReturnPackage> returns = returnMapper.selectList(new LambdaQueryWrapper<ReturnPackage>()
                .ge(ReturnPackage::getCreateTime, since));
        List<CustomsDeclaration> decls = declMapper.selectList(null);

        long onSaleSku = skuMapper.selectCount(new LambdaQueryWrapper<CrossSku>().eq(CrossSku::getStatus, 1));
        long pendingDecl = orderMapper.selectCount(new LambdaQueryWrapper<CrossOrder>()
                .eq(CrossOrder::getStatus, "待报关"));
        long clearingStuck = decls.stream()
                .filter(d -> "查验中".equals(d.getStatus()))
                .filter(d -> d.getCreateTime() != null
                        && Duration.between(d.getCreateTime(), LocalDateTime.now()).toDays() > 5)
                .count();
        double avgClear = decls.stream().filter(d -> d.getReleaseTime() != null)
                .mapToLong(d -> Duration.between(d.getCreateTime(), d.getReleaseTime()).toDays())
                .average().orElse(0);
        Map<Long, LocalDateTime> signedAt = signedMap();
        double avgDelivery = orders.stream().filter(o -> signedAt.containsKey(o.getId()))
                .mapToLong(o -> Duration.between(o.getCreateTime(), signedAt.get(o.getId())).toDays())
                .average().orElse(0);
        double returnRate = orders.isEmpty() ? 0 : returns.size() * 100.0 / orders.size();
        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long rateAdjust = rateMapper.selectCount(new LambdaQueryWrapper<ExchangeRate>()
                .ge(ExchangeRate::getCreateTime, monthStart));
        int onhand = stockMapper.selectList(null).stream().mapToInt(WarehouseStock::getOnhandQty).sum();
        // 库存周转天数 = 当前在库总量 ÷ 日均出库件数
        // 日均出库件数按「近 30 天订单数 × 每单平均 1.6 件 ÷ 30」估算（订单表只记金额不记件数，
        // 跨境小包以 1-2 件为主，取 1.6 为经验均值），口径写在看板卡片副标题里，避免歧义。
        long recentOrders = orders.stream()
                .filter(o -> o.getCreateTime() != null && o.getCreateTime().isAfter(LocalDateTime.now().minusDays(30)))
                .count();
        double dailyOut = recentOrders * 1.6 / 30.0;
        int turnover = dailyOut <= 0 ? 0 : (int) Math.round(onhand / dailyOut);

        Map<String, Object> m = new LinkedHashMap<>();
        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("onSaleSku", onSaleSku);
        kpi.put("pendingDecl", pendingDecl);
        kpi.put("clearingStuck", clearingStuck);
        kpi.put("avgClearDays", round1(avgClear));
        kpi.put("avgDeliveryDays", round1(avgDelivery));
        kpi.put("returnRate", round1(returnRate));
        kpi.put("rateAdjust", rateAdjust);
        kpi.put("turnoverDays", turnover);
        m.put("kpi", kpi);

        // 图 1：近 N 天订单量与妥投时效
        Map<String, Object> daily = new LinkedHashMap<>();
        List<String> cats = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        List<Double> avgDays = new ArrayList<>();
        for (int i = Math.min(days, 30) - 1; i >= 0; i--) {
            LocalDate d = LocalDate.now().minusDays(i);
            cats.add(d.toString().substring(5));
            List<CrossOrder> day = orders.stream()
                    .filter(o -> o.getCreateTime().toLocalDate().equals(d)).collect(Collectors.toList());
            counts.add(day.size());
            avgDays.add(round1(day.stream().filter(o -> signedAt.containsKey(o.getId()))
                    .mapToLong(o -> Duration.between(o.getCreateTime(), signedAt.get(o.getId())).toDays())
                    .average().orElse(0)));
        }
        daily.put("dates", cats);
        daily.put("counts", counts);
        daily.put("avgDelivery", avgDays);
        m.put("daily", daily);

        // 图 2：目的国分布
        Map<String, Long> byCountry = orders.stream()
                .collect(Collectors.groupingBy(CrossOrder::getDestCountry, LinkedHashMap::new, Collectors.counting()));
        m.put("countryDist", byCountry.entrySet().stream().map(e -> {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("name", e.getKey());
            x.put("value", e.getValue());
            return x;
        }).collect(Collectors.toList()));

        // 图 3：航线时效（标准 vs 实际均值）
        m.put("routeTime", routeTime(orders, signedAt));

        // 图 4：汇率走势（USD/CNY 中间价）
        m.put("rateTrend", rateMapper.selectList(new LambdaQueryWrapper<ExchangeRate>()
                        .eq(ExchangeRate::getCurrencyPair, "USD/CNY")
                        .orderByAsc(ExchangeRate::getEffectTime)).stream()
                .map(r -> {
                    Map<String, Object> x = new LinkedHashMap<>();
                    x.put("date", r.getEffectTime().toLocalDate().toString().substring(5));
                    x.put("mid", r.getMidRate());
                    return x;
                }).collect(Collectors.toList()));

        // 图 5：退件原因占比
        m.put("returnReasons", returns.stream()
                .collect(Collectors.groupingBy(ReturnPackage::getReturnReason, LinkedHashMap::new, Collectors.counting()))
                .entrySet().stream().map(e -> {
                    Map<String, Object> x = new LinkedHashMap<>();
                    x.put("name", e.getKey());
                    x.put("value", e.getValue());
                    return x;
                }).collect(Collectors.toList()));

        // 图 6：各海外仓库存水位（已用 / 可用库容）
        m.put("stockLevel", whMapper.selectList(new LambdaQueryWrapper<OverseaWarehouse>()
                        .orderByAsc(OverseaWarehouse::getId)).stream().map(w -> {
                    Map<String, Object> x = new LinkedHashMap<>();
                    x.put("name", w.getName());
                    x.put("used", w.getUsedVolume());
                    x.put("available", w.getAvailableVolume());
                    x.put("rate", w.getAvailableVolume().compareTo(BigDecimal.ZERO) == 0 ? 0
                            : w.getUsedVolume().multiply(new BigDecimal("100"))
                            .divide(w.getAvailableVolume(), 1, RoundingMode.HALF_UP));
                    return x;
                }).collect(Collectors.toList()));

        m.put("caliber", "统计区间：最近 " + days + " 天；妥投天数 = 签收节点 - 下单时间；"
                + "清关时长 = 放行时间 - 申报时间（自然日）；汇率基准 USD/CNY 最新生效中间价");
        return m;
    }

    private Map<Long, LocalDateTime> signedMap() {
        return trackMapper.selectList(new LambdaQueryWrapper<LogisticsTrack>()
                        .eq(LogisticsTrack::getNodeType, "签收")).stream()
                .collect(Collectors.toMap(LogisticsTrack::getOrderId, LogisticsTrack::getHappenTime,
                        (a, b) -> a));
    }

    private List<Map<String, Object>> routeTime(List<CrossOrder> orders, Map<Long, LocalDateTime> signedAt) {
        Map<String, Integer> std = new LinkedHashMap<>();
        std.put("CN-US-LAX", 12);
        std.put("CN-US-NYC", 14);
        std.put("CN-GB-LHR", 10);
        std.put("CN-GB-MAN", 13);
        std.put("CN-DE-FRA", 19);
        std.put("CN-JP-NRT", 7);
        std.put("CN-AU-SYD", 17);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : std.entrySet()) {
            String country = e.getKey().substring(3, 5);
            List<Long> used = orders.stream()
                    .filter(o -> country.equals(o.getDestCountry()) && signedAt.containsKey(o.getId()))
                    .map(o -> Duration.between(o.getCreateTime(), signedAt.get(o.getId())).toDays())
                    .collect(Collectors.toList());
            long p50 = used.isEmpty() ? 0 : used.stream().sorted().collect(Collectors.toList()).get(used.size() / 2);
            long p90 = used.isEmpty() ? 0 : used.stream().sorted()
                    .collect(Collectors.toList()).get(Math.min(used.size() - 1, (int) Math.round(used.size() * 0.9) - 1));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("route", e.getKey());
            m.put("standard", e.getValue());
            m.put("p50", p50);
            m.put("p90", p90);
            m.put("orders", used.size());
            m.put("overtime", used.stream().filter(d -> d > e.getValue() + 3).count());
            out.add(m);
        }
        return out;
    }

    private double round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}
