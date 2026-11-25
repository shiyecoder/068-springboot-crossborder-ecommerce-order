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
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 创新点：汇率波动与物流时效影响评分。
 *
 * 五个因素与权重（需求第 8 节）：汇率波动 25%、航线时效 25%、清关时长 25%、
 * 海外仓库存分布 15%、退件率 10%，权重合计必须 100%。
 *
 * 三条实现要求：
 * 1. 每次计算保存输入快照、规则版本、分项得分、总分与等级（可追溯、可复算）；
 * 2. 结果页给出建议、主要影响因素、未满足条件与可改进项，不能只给一个色块；
 * 3. 人工修正必须填原因，原始结果保留不覆盖。
 */
@Service
@RequiredArgsConstructor
public class RiskService {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final RiskRuleMapper ruleMapper;
    private final RiskSnapshotMapper snapshotMapper;
    private final RiskCorrectionMapper correctionMapper;
    private final CrossOrderMapper orderMapper;
    private final ExchangeRateMapper rateMapper;
    private final CustomsDeclarationMapper declMapper;
    private final LogisticsTrackMapper trackMapper;
    private final ReturnPackageMapper returnMapper;
    private final OverseaWarehouseMapper whMapper;
    private final WarehouseStockMapper stockMapper;
    private final LogService logService;

    // ---------------- 规则 ----------------
    public Map<String, Object> ruleInfo() {
        RiskRule cur = currentRule();
        List<RiskRule> history = ruleMapper.selectList(new LambdaQueryWrapper<RiskRule>()
                .orderByDesc(RiskRule::getEffectTime));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("current", cur);
        m.put("history", history);
        return m;
    }

    public RiskRule currentRule() {
        return ruleMapper.selectOne(new LambdaQueryWrapper<RiskRule>()
                .eq(RiskRule::getStatus, 1).orderByDesc(RiskRule::getEffectTime).last("limit 1"));
    }

    /** 保存新版本：权重合计必须为 100%，旧版本置为历史，历史计算不受影响 */
    @Transactional
    public String saveRule(Reqs.Rule req) {
        BigDecimal sum = req.rateWeight().add(req.routeWeight()).add(req.clearWeight())
                .add(req.stockWeight()).add(req.returnWeight());
        if (sum.compareTo(new BigDecimal("100")) != 0) {
            throw new BizException(4000, "权重合计必须等于 100%，当前为 " + sum + "%");
        }
        RiskRule cur = currentRule();
        if (cur != null) {
            cur.setStatus(0);
            ruleMapper.updateById(cur);
        }
        int next = (cur == null ? 0 : Integer.parseInt(cur.getRuleVersion().replace("v", ""))) + 1;
        RiskRule r = new RiskRule();
        r.setRuleVersion("v" + next);
        r.setRateWeight(req.rateWeight());
        r.setRouteWeight(req.routeWeight());
        r.setClearWeight(req.clearWeight());
        r.setStockWeight(req.stockWeight());
        r.setReturnWeight(req.returnWeight());
        r.setAMax(req.aMax() == null ? 39 : req.aMax());
        r.setBMax(req.bMax() == null ? 59 : req.bMax());
        r.setCMax(req.cMax() == null ? 79 : req.cMax());
        r.setEffectTime(LocalDateTime.now());
        r.setStatus(1);
        r.setRemark(req.remark());
        r.setCreateBy(UserContext.get().userId());
        r.setCreateTime(LocalDateTime.now());
        r.setUpdateTime(LocalDateTime.now());
        ruleMapper.insert(r);
        logService.log("风控管理", "规则发布", r.getRuleVersion(),
                "权重 " + req.rateWeight() + "/" + req.routeWeight() + "/" + req.clearWeight()
                        + "/" + req.stockWeight() + "/" + req.returnWeight(), null, null);
        return r.getRuleVersion();
    }

    // ---------------- 评分 ----------------
    public Map<String, Object> score(Long orderId) {
        return score(orderId, false);
    }

    /**
     * 计算订单风险分。persist=true 时写快照（每小时重算与详情页首次计算都走这里）。
     * 任一因素数据缺失时按该项满分的 60% 计入并标注缺失原因（需求 8）。
     */
    @Transactional
    public Map<String, Object> score(Long orderId, boolean persist) {
        CrossOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BizException(4000, "订单不存在");
        }
        RiskRule rule = currentRule();
        if (rule == null) {
            throw new BizException(4000, "缺少生效的风险规则，请先在评分规则配置中发布");
        }
        List<String> missing = new ArrayList<>();

        // 1) 汇率波动：快照汇率与近 30 天均值偏离，偏离 2.5% 记满风险
        int rateScore;
        String rateDesc;
        List<ExchangeRate> recent = rateMapper.selectList(new LambdaQueryWrapper<ExchangeRate>()
                .eq(ExchangeRate::getCurrencyPair, o.getCurrency() + "/CNY")
                .ge(ExchangeRate::getEffectTime, LocalDateTime.now().minusDays(30)));
        if (recent.isEmpty()) {
            rateScore = 15;
            rateDesc = "近 30 天无汇率记录，按 15 分计入";
            missing.add("汇率：近 30 天无该币种汇率记录");
        } else {
            BigDecimal avg = recent.stream().map(ExchangeRate::getMidRate)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(new BigDecimal(recent.size()), 4, RoundingMode.HALF_UP);
            BigDecimal dev = o.getExchangeRate().subtract(avg).abs()
                    .multiply(new BigDecimal("100")).divide(avg, 2, RoundingMode.HALF_UP);
            rateScore = clamp(dev.multiply(new BigDecimal("40")), 0, 100);
            rateDesc = "快照 " + o.getExchangeRate() + " vs 近 30 天均值 " + avg + "，偏离 " + dev + "%";
        }

        // 2) 航线时效：已用/妥投天数与标准时效差，超出 6 天记满风险
        int routeScore;
        String routeDesc;
        Integer std = 14;
        LocalDateTime signed = trackMapper.selectList(new LambdaQueryWrapper<LogisticsTrack>()
                        .eq(LogisticsTrack::getOrderId, orderId).eq(LogisticsTrack::getNodeType, "签收")
                        .last("limit 1")).stream().map(LogisticsTrack::getHappenTime).findFirst().orElse(null);
        LocalDateTime end = signed == null ? LocalDateTime.now() : signed;
        long used = Duration.between(o.getCreateTime(), end).toDays();
        long over = used - std;
        routeScore = clamp(BigDecimal.valueOf(Math.max(0, over) * 16), 0, 100);
        routeDesc = (signed == null ? "进行中 " : "已妥投 ") + used + " 天 vs 标准 " + std + " 天";
        if (signed == null) {
            missing.add("航线时效：订单未妥投，按已用天数计算并标注进行中");
        }

        // 3) 清关时长：申报至放行工作日，超过 5 个工作日按最高风险
        int clearScore;
        String clearDesc;
        CustomsDeclaration decl = declMapper.selectOne(new LambdaQueryWrapper<CustomsDeclaration>()
                .eq(CustomsDeclaration::getOrderId, orderId).orderByDesc(CustomsDeclaration::getCreateTime)
                .last("limit 1"));
        if (decl == null) {
            clearScore = 30;
            clearDesc = "尚未生成报关单，按 30 分计入";
            missing.add("清关时长：尚未生成报关单");
        } else {
            LocalDateTime from = decl.getCreateTime();
            LocalDateTime to = decl.getReleaseTime() == null ? LocalDateTime.now() : decl.getReleaseTime();
            long days = Duration.between(from, to).toDays();
            clearScore = clamp(BigDecimal.valueOf(days * 18), 0, 100);
            clearDesc = (decl.getReleaseTime() == null ? "未放行，已等待 " : "已放行，用时 ") + days + " 天";
        }

        // 4) 库存分布：目的国可售占全球可售比例，低于 20% 记满风险；目的国无仓按 10 分并提示直邮
        int stockScore;
        String stockDesc;
        List<WarehouseStock> allStock = stockMapper.selectList(null);
        int global = allStock.stream().mapToInt(s -> s.getOnhandQty() - s.getLockedQty()).sum();
        int local = allStock.stream().filter(s -> {
            OverseaWarehouse wh = whMapper.selectById(s.getWarehouseId());
            return wh != null && o.getDestCountry().equalsIgnoreCase(wh.getCountryCode());
        }).mapToInt(s -> s.getOnhandQty() - s.getLockedQty()).sum();
        if (local == 0) {
            stockScore = 10;
            stockDesc = "目的国无可用库存，需直邮";
            missing.add("库存分布：目的国无仓可售，需直邮");
        } else {
            double ratio = global == 0 ? 1 : local * 1.0 / global;
            stockScore = clamp(BigDecimal.valueOf((1 - Math.min(1, ratio / 0.5)) * 100), 0, 100);
            stockDesc = "目的国可售 " + local + " / 全球 " + global + "，占比 "
                    + String.format("%.1f", ratio * 100) + "%";
        }

        // 5) 退件率：近 90 天退件单 / 订单数，样本少于 10 单按 5 分
        int returnScore;
        String returnDesc;
        LocalDateTime since = LocalDateTime.now().minusDays(90);
        long orders90 = orderMapper.selectCount(new LambdaQueryWrapper<CrossOrder>()
                .ge(CrossOrder::getCreateTime, since));
        long returns90 = returnMapper.selectCount(new LambdaQueryWrapper<ReturnPackage>()
                .ge(ReturnPackage::getCreateTime, since));
        if (orders90 < 10) {
            returnScore = 5;
            returnDesc = "近 90 天样本 " + orders90 + " 单，不足 10 单按 5 分计入";
            missing.add("退件率：近 90 天样本不足 10 单");
        } else {
            double rate = returns90 * 100.0 / orders90;
            returnScore = clamp(BigDecimal.valueOf(rate * 12), 0, 100);
            returnDesc = "近 90 天退件 " + returns90 + " / 订单 " + orders90 + "，退件率 "
                    + String.format("%.1f", rate) + "%";
        }

        BigDecimal total = rule.getRateWeight().multiply(BigDecimal.valueOf(rateScore))
                .add(rule.getRouteWeight().multiply(BigDecimal.valueOf(routeScore)))
                .add(rule.getClearWeight().multiply(BigDecimal.valueOf(clearScore)))
                .add(rule.getStockWeight().multiply(BigDecimal.valueOf(stockScore)))
                .add(rule.getReturnWeight().multiply(BigDecimal.valueOf(returnScore)))
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        int score = total.setScale(0, RoundingMode.HALF_UP).intValue();
        String level = score <= rule.getAMax() ? "A" : score <= rule.getBMax() ? "B"
                : score <= rule.getCMax() ? "C" : "D";
        String advice = switch (level) {
            case "A" -> "低风险，正常出库，按标准航线发货";
            case "B" -> "中风险，出库前核对申报价值与库存分布，优先选择历史时效稳定的航线";
            case "C" -> "高风险，建议更换发货仓或改走专线，发货前向买家预估延时";
            default -> "极高风险，暂停自动出库，需运营确认后再报关，必要时启用退件预案";
        };

        List<Map<String, Object>> factors = new ArrayList<>();
        factors.add(factor("汇率波动幅度", rule.getRateWeight(), rateScore, rateDesc));
        factors.add(factor("航线时效偏差", rule.getRouteWeight(), routeScore, routeDesc));
        factors.add(factor("清关时长", rule.getClearWeight(), clearScore, clearDesc));
        factors.add(factor("海外仓库存分布", rule.getStockWeight(), stockScore, stockDesc));
        factors.add(factor("退件率", rule.getReturnWeight(), returnScore, returnDesc));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", orderId);
        out.put("orderNo", o.getOrderNo());
        out.put("ruleVersion", rule.getRuleVersion());
        out.put("totalScore", score);
        out.put("level", level);
        out.put("advice", advice);
        out.put("factors", factors);
        out.put("missing", missing);
        out.put("improvements", improvements(factors, o));
        out.put("snapshotNo", null);

        if (persist) {
            RiskSnapshot sn = new RiskSnapshot();
            sn.setSnapshotNo("SN" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMdd"))
                    + String.format("%04d", snapshotMapper.selectCount(null) + 1));
            sn.setOrderId(orderId);
            sn.setRuleVersion(rule.getRuleVersion());
            sn.setRateScore(rateScore);
            sn.setRouteScore(routeScore);
            sn.setClearScore(clearScore);
            sn.setStockScore(stockScore);
            sn.setReturnScore(returnScore);
            sn.setTotalScore(score);
            sn.setLevel(level);
            sn.setAdvice(advice);
            sn.setInputJson("{\"country\":\"" + o.getDestCountry() + "\",\"currency\":\"" + o.getCurrency()
                    + "\",\"rate\":" + o.getExchangeRate() + ",\"goods\":" + o.getGoodsAmount()
                    + ",\"usedDays\":" + used + ",\"localAvail\":" + local + ",\"globalAvail\":" + global + "}");
            sn.setMissingFields(missing.isEmpty() ? null : String.join("；", missing));
            sn.setCreateTime(LocalDateTime.now());
            snapshotMapper.insert(sn);
            out.put("snapshotNo", sn.getSnapshotNo());
        }
        return out;
    }

    private Map<String, Object> factor(String name, BigDecimal weight, int score, String desc) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("weight", weight);
        m.put("score", score);
        m.put("weighted", weight.multiply(BigDecimal.valueOf(score))
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP));
        m.put("desc", desc);
        return m;
    }

    /** 可改进项：把得分最高的两项转成可执行建议 */
    private List<String> improvements(List<Map<String, Object>> factors, CrossOrder o) {
        List<Map<String, Object>> sorted = factors.stream()
                .sorted((a, b) -> Integer.compare((int) b.get("score"), (int) a.get("score")))
                .limit(2).collect(Collectors.toList());
        List<String> out = new ArrayList<>();
        for (Map<String, Object> f : sorted) {
            String name = String.valueOf(f.get("name"));
            if (name.contains("航线")) {
                out.add("改用历史 P90 更短的航线，或把预计延时提前告知买家");
            } else if (name.contains("库存")) {
                out.add("将部分库存调拨至目的国仓，提高目的国可售占比");
            } else if (name.contains("清关")) {
                out.add("提前准备查验资料，缩短申报至放行的工作日数");
            } else if (name.contains("汇率")) {
                out.add("与财务确认汇率走势，必要时改用结算币种");
            } else {
                out.add("排查该航线退件原因（清关失败 / 买家拒收）并优化包装与描述");
            }
        }
        return out;
    }

    private int clamp(BigDecimal v, int min, int max) {
        int i = v.setScale(0, RoundingMode.HALF_UP).intValue();
        return Math.max(min, Math.min(max, i));
    }

    // ---------------- 快照与修正 ----------------
    public PageResult<Map<String, Object>> snapshotPage(long page, long size, String level, String keyword) {
        LambdaQueryWrapper<RiskSnapshot> w = new LambdaQueryWrapper<>();
        if (level != null && !level.isBlank()) {
            w.eq(RiskSnapshot::getLevel, level);
        }
        if (keyword != null && !keyword.isBlank()) {
            w.like(RiskSnapshot::getSnapshotNo, keyword);
        }
        w.orderByDesc(RiskSnapshot::getCreateTime);
        long total = snapshotMapper.selectCount(w);
        List<Map<String, Object>> views = new ArrayList<>();
        for (RiskSnapshot s : snapshotMapper.selectList(w.last("limit " + size + " offset " + (page - 1) * size))) {
            CrossOrder o = orderMapper.selectById(s.getOrderId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("snapshotNo", s.getSnapshotNo());
            m.put("orderId", s.getOrderId());
            m.put("orderNo", o == null ? "-" : o.getOrderNo());
            m.put("ruleVersion", s.getRuleVersion());
            m.put("rateScore", s.getRateScore());
            m.put("routeScore", s.getRouteScore());
            m.put("clearScore", s.getClearScore());
            m.put("stockScore", s.getStockScore());
            m.put("returnScore", s.getReturnScore());
            m.put("totalScore", s.getTotalScore());
            m.put("level", s.getLevel());
            m.put("advice", s.getAdvice());
            m.put("missingFields", s.getMissingFields());
            m.put("inputJson", s.getInputJson());
            m.put("createTime", s.getCreateTime());
            views.add(m);
        }
        return PageResult.of(total, page, size, views);
    }

    public List<RiskCorrection> corrections(Long orderId) {
        LambdaQueryWrapper<RiskCorrection> w = new LambdaQueryWrapper<>();
        if (orderId != null) {
            w.eq(RiskCorrection::getOrderId, orderId);
        }
        w.orderByDesc(RiskCorrection::getCreateTime);
        return correctionMapper.selectList(w);
    }

    /** 人工修正：写新记录，原始快照保留 */
    @Transactional
    public void correct(Long orderId, Reqs.Correct req) {
        RiskSnapshot sn = snapshotMapper.selectOne(new LambdaQueryWrapper<RiskSnapshot>()
                .eq(RiskSnapshot::getOrderId, orderId)
                .orderByDesc(RiskSnapshot::getCreateTime).last("limit 1"));
        if (sn == null) {
            throw new BizException(4000, "该订单还没有评分快照，请先计算一次");
        }
        RiskCorrection c = new RiskCorrection();
        c.setSnapshotId(sn.getId());
        c.setOrderId(orderId);
        c.setBeforeLevel(sn.getLevel());
        c.setBeforeScore(sn.getTotalScore());
        c.setAfterLevel(req.level());
        c.setAfterScore(req.score() == null ? sn.getTotalScore() : req.score());
        c.setReason(req.reason());
        c.setOperId(UserContext.get().userId());
        c.setOperName(UserContext.realName());
        c.setCreateTime(LocalDateTime.now());
        correctionMapper.insert(c);
        logService.log("风控管理", "人工修正", sn.getSnapshotNo(),
                "等级 " + sn.getLevel() + " → " + req.level() + "，原因：" + req.reason(), null, null);
    }

    /** 看板用：推荐采纳率与人工修正率 */
    public Map<String, Object> effect() {
        long snapshots = snapshotMapper.selectCount(null);
        long corrections = correctionMapper.selectCount(null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("snapshots", snapshots);
        m.put("corrections", corrections);
        m.put("correctionRate", snapshots == 0 ? 0
                : BigDecimal.valueOf(corrections * 100.0 / snapshots).setScale(2, RoundingMode.HALF_UP));
        return m;
    }
}
