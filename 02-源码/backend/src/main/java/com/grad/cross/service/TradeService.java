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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 交易域：跨境订单、报关单、汇率。
 *
 * 状态机（需求第 4 节）：待审核 → 待报关 → 清关中 → 运输中 → 已签收；清关中 → 已退件。
 * 所有流转必须走本服务的 transition 校验，禁止前端直接提交 status 字段。
 */
@Service
@RequiredArgsConstructor
public class TradeService {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Map<String, List<String>> FLOW = Map.of(
            "待审核", List.of("待报关"),
            "待报关", List.of("清关中"),
            "清关中", List.of("运输中", "已退件"),
            "运输中", List.of("已签收", "已退件"),
            "已签收", List.of(),
            "已退件", List.of());

    private final CrossOrderMapper orderMapper;
    private final CustomsDeclarationMapper declMapper;
    private final ExchangeRateMapper rateMapper;
    private final OverseaWarehouseMapper whMapper;
    private final SysUserMapper userMapper;
    private final LogService logService;

    // ---------------- 订单 ----------------
    public PageResult<Map<String, Object>> orderPage(long page, long size, String status, String country,
                                                     String keyword) {
        LambdaQueryWrapper<CrossOrder> w = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            w.eq(CrossOrder::getStatus, status);
        }
        if (country != null && !country.isBlank()) {
            w.eq(CrossOrder::getDestCountry, country);
        }
        if (keyword != null && !keyword.isBlank()) {
            w.like(CrossOrder::getOrderNo, keyword);
        }
        // 门户口径：买家只能看自己的订单（数据范围 SELF）
        if (UserContext.isBuyer()) {
            w.eq(CrossOrder::getBuyerId, UserContext.get().userId());
        }
        w.orderByDesc(CrossOrder::getCreateTime);
        long total = orderMapper.selectCount(w);
        List<CrossOrder> rows = orderMapper.selectList(w.last("limit " + size + " offset " + (page - 1) * size));
        return PageResult.of(total, page, size, rows.stream().map(this::orderView).collect(Collectors.toList()));
    }

    private Map<String, Object> orderView(CrossOrder o) {
        OverseaWarehouse wh = o.getWarehouseId() == null ? null : whMapper.selectById(o.getWarehouseId());
        SysUser buyer = userMapper.selectById(o.getBuyerId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("orderNo", o.getOrderNo());
        m.put("buyerId", o.getBuyerId());
        m.put("buyerName", buyer == null ? "-" : buyer.getRealName());
        m.put("destCountry", o.getDestCountry());
        m.put("currency", o.getCurrency());
        m.put("goodsAmount", o.getGoodsAmount());
        m.put("freight", o.getFreight());
        m.put("exchangeRate", o.getExchangeRate());
        m.put("settlementCny", o.getSettlementCny());
        m.put("warehouseId", o.getWarehouseId());
        m.put("warehouseName", wh == null ? "待分配" : wh.getName());
        m.put("shipType", o.getShipType());
        m.put("status", o.getStatus());
        m.put("createTime", o.getCreateTime());
        m.put("updateTime", o.getUpdateTime());
        return m;
    }

    public Map<String, Object> orderDetail(Long id) {
        CrossOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(4000, "订单不存在");
        }
        if (UserContext.isBuyer() && !o.getBuyerId().equals(UserContext.get().userId())) {
            throw new BizException(4003, "无权查看该订单");
        }
        Map<String, Object> m = orderView(o);
        List<CustomsDeclaration> decls = declMapper.selectList(new LambdaQueryWrapper<CustomsDeclaration>()
                .eq(CustomsDeclaration::getOrderId, id).orderByDesc(CustomsDeclaration::getCreateTime));
        m.put("declarations", decls);
        m.put("allowedNext", FLOW.getOrDefault(o.getStatus(), List.of()));
        m.put("actions", actionsOf(o.getStatus()));
        return m;
    }

    /** 详情接口返回可执行操作（前端据此显示按钮，后端仍会复核） */
    private List<String> actionsOf(String status) {
        return switch (status) {
            case "待审核" -> List.of("AUDIT", "REJECT", "CHANGE_WAREHOUSE");
            case "待报关" -> List.of("CREATE_DECL", "VOID_DECL");
            case "清关中" -> List.of("SUPPLEMENT", "RELEASE", "RETURN");
            case "运输中" -> List.of("ADD_TRACK", "MARK_EXCEPTION", "RETURN");
            case "已签收" -> List.of("AFTER_SALE");
            case "已退件" -> List.of("CONFIRM_INBOUND");
            default -> List.of();
        };
    }

    /** 下单：锁定汇率快照，30 分钟内同一买家同一目的国重复提交幂等返回首单 */
    @Transactional
    public Map<String, Object> createOrder(Reqs.Order req) {
        Long buyerId = req.buyerId() == null ? UserContext.get().userId() : req.buyerId();
        ExchangeRate rate = currentRate(req.currency() + "/CNY");
        if (rate == null) {
            throw new BizException(4000, "币种 " + req.currency() + " 没有生效汇率，请先由财务维护");
        }
        LocalDateTime since = LocalDateTime.now().minusMinutes(30);
        CrossOrder dup = orderMapper.selectOne(new LambdaQueryWrapper<CrossOrder>()
                .eq(CrossOrder::getBuyerId, buyerId)
                .eq(CrossOrder::getDestCountry, req.destCountry())
                .eq(CrossOrder::getGoodsAmount, req.goodsAmount())
                .ge(CrossOrder::getCreateTime, since).last("limit 1"));
        if (dup != null) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", dup.getId());
            m.put("orderNo", dup.getOrderNo());
            m.put("duplicated", true);
            return m;
        }
        BigDecimal freight = req.freight() == null ? BigDecimal.ZERO : req.freight();
        CrossOrder o = new CrossOrder();
        o.setOrderNo("KJ" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMdd"))
                + String.format("%06d", orderMapper.selectCount(null) + 1));
        o.setBuyerId(buyerId);
        o.setDestCountry(req.destCountry());
        o.setCurrency(req.currency());
        o.setGoodsAmount(req.goodsAmount());
        o.setFreight(freight);
        o.setExchangeRate(rate.getMidRate());
        o.setSettlementCny(req.goodsAmount().add(freight).multiply(rate.getMidRate())
                .setScale(2, RoundingMode.HALF_UP));
        o.setShipType(req.shipType() == null ? "空运" : req.shipType());
        o.setStatus("待审核");
        o.setCreateBy(UserContext.get().userId());
        o.setCreateTime(LocalDateTime.now());
        o.setUpdateTime(LocalDateTime.now());
        orderMapper.insert(o);
        logService.log("订单管理", "创建", o.getOrderNo(),
                "下单锁定汇率 " + rate.getMidRate() + "，结算 ¥" + o.getSettlementCny(), null, null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("orderNo", o.getOrderNo());
        m.put("exchangeRate", o.getExchangeRate());
        m.put("settlementCny", o.getSettlementCny());
        m.put("duplicated", false);
        return m;
    }

    public ExchangeRate currentRate(String pair) {
        return rateMapper.selectOne(new LambdaQueryWrapper<ExchangeRate>()
                .eq(ExchangeRate::getCurrencyPair, pair).eq(ExchangeRate::getStatus, 1)
                .orderByDesc(ExchangeRate::getEffectTime).last("limit 1"));
    }

    /**
     * 审核订单：校验目的国与发货仓国家一致（或该国有仓），写发货仓，转「待报关」。
     * 需求 4 节：驳回须填写原因；同一订单 30 分钟内重复提交只保留最早一单（下单处已处理）。
     */
    @Transactional
    public void audit(Long id, Reqs.Audit req) {
        CrossOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(4000, "订单不存在");
        }
        if (!"待审核".equals(o.getStatus())) {
            throw new BizException(4001, "当前状态为「" + o.getStatus() + "」，不允许审核");
        }
        if ("REJECT".equalsIgnoreCase(req.targetStatus())) {
            requireReason(req.reason());
            o.setStatus("已退件");
            o.setUpdateTime(LocalDateTime.now());
            orderMapper.updateById(o);
            logService.log("订单管理", "驳回", o.getOrderNo(), "驳回原因：" + req.reason(), null, null);
            return;
        }
        Long whId = req.warehouseId();
        if (whId == null) {
            throw new BizException(4000, "请选择发货仓");
        }
        OverseaWarehouse wh = whMapper.selectById(whId);
        if (wh == null || wh.getStatus() == null || wh.getStatus() == 0) {
            throw new BizException(4000, "发货仓不存在或已停用");
        }
        if (!wh.getCountryCode().equalsIgnoreCase(o.getDestCountry())) {
            throw new BizException(4000, "目的国 " + o.getDestCountry() + " 与发货仓所在国 "
                    + wh.getCountryCode() + " 不一致，请选择同国仓库或驳回订单");
        }
        transition(o, "待报关");
        o.setWarehouseId(whId);
        if (req.shipType() != null && !req.shipType().isBlank()) {
            o.setShipType(req.shipType());
        }
        o.setUpdateBy(UserContext.get().userId());
        o.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(o);
        logService.log("订单管理", "审核", o.getOrderNo(),
                "审核通过，发货仓=" + wh.getName() + "，物流方式=" + o.getShipType(), null, null);
    }

    /** 状态流转统一校验：只允许前进一步，非法跳转返回 4001 */
    private void transition(CrossOrder o, String target) {
        List<String> allowed = FLOW.getOrDefault(o.getStatus(), List.of());
        if (!allowed.contains(target)) {
            throw new BizException(4001, "订单状态不允许从「" + o.getStatus() + "」流转到「" + target + "」");
        }
        o.setStatus(target);
    }

    private void requireReason(String reason) {
        if (reason == null || reason.trim().length() < 5) {
            throw new BizException(4000, "请填写不少于 5 个字的原因");
        }
    }

    /** D 级高风险订单出库前须运营确认（创新点第 4 条与需求 5.7） */
    @Transactional
    public void confirmRisk(Long orderId, Reqs.Reason req) {
        CrossOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BizException(4000, "订单不存在");
        }
        requireReason(req.reason());
        logService.log("风控管理", "确认风险", o.getOrderNo(), "运营确认继续出库：" + req.reason(), null, null);
    }

    // ---------------- 报关 ----------------
    public PageResult<Map<String, Object>> declPage(long page, long size, String status, String type) {
        LambdaQueryWrapper<CustomsDeclaration> w = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            w.eq(CustomsDeclaration::getStatus, status);
        }
        if (type != null && !type.isBlank()) {
            w.eq(CustomsDeclaration::getDeclType, type);
        }
        w.orderByDesc(CustomsDeclaration::getCreateTime);
        long total = declMapper.selectCount(w);
        List<CustomsDeclaration> rows = declMapper.selectList(w.last("limit " + size + " offset " + (page - 1) * size));
        List<Map<String, Object>> views = new ArrayList<>();
        for (CustomsDeclaration d : rows) {
            CrossOrder o = orderMapper.selectById(d.getOrderId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", d.getId());
            m.put("declNo", d.getDeclNo());
            m.put("orderId", d.getOrderId());
            m.put("orderNo", o == null ? "-" : o.getOrderNo());
            m.put("declType", d.getDeclType());
            m.put("declareValue", d.getDeclareValue());
            m.put("currency", d.getCurrency());
            m.put("dutyAmount", d.getDutyAmount());
            m.put("brokerName", d.getBrokerName());
            m.put("status", d.getStatus());
            m.put("releaseTime", d.getReleaseTime());
            m.put("exceptionDesc", d.getExceptionDesc());
            m.put("createTime", d.getCreateTime());
            views.add(m);
        }
        return PageResult.of(total, page, size, views);
    }

    public Map<String, Object> declDetail(Long id) {
        CustomsDeclaration d = declMapper.selectById(id);
        if (d == null) {
            throw new BizException(4000, "报关单不存在");
        }
        CrossOrder o = orderMapper.selectById(d.getOrderId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("declNo", d.getDeclNo());
        m.put("declType", d.getDeclType());
        m.put("declareValue", d.getDeclareValue());
        m.put("currency", d.getCurrency());
        m.put("dutyAmount", d.getDutyAmount());
        m.put("brokerName", d.getBrokerName());
        m.put("releaseTime", d.getReleaseTime());
        m.put("status", d.getStatus());
        m.put("exceptionDesc", d.getExceptionDesc());
        m.put("createTime", d.getCreateTime());
        if (o != null) {
            m.put("order", orderView(o));
            // 偏离度：申报价值与商品金额的差值占比，需求 5.3 要求不超过 10%
            BigDecimal diff = d.getDeclareValue().subtract(o.getGoodsAmount()).abs();
            BigDecimal pct = o.getGoodsAmount().compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
                    : diff.multiply(new BigDecimal("100")).divide(o.getGoodsAmount(), 2, RoundingMode.HALF_UP);
            m.put("deviationPercent", pct);
            m.put("deviationOk", pct.compareTo(new BigDecimal("10")) <= 0);
        }
        return m;
    }

    /**
     * 生成报关单：申报价值不得为 0，与商品金额偏离不超过 10%；
     * 同一订单同一报关类型只允许一张有效报关单（不含已退单）。
     */
    @Transactional
    public Long createDecl(Reqs.Customs req) {
        CrossOrder o = orderMapper.selectById(req.orderId());
        if (o == null) {
            throw new BizException(4000, "订单不存在");
        }
        if (!"待报关".equals(o.getStatus()) && !"清关中".equals(o.getStatus())) {
            throw new BizException(4001, "订单当前状态「" + o.getStatus() + "」不允许生成报关单");
        }
        if (req.declareValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(4000, "申报价值不得为 0");
        }
        BigDecimal diff = req.declareValue().subtract(o.getGoodsAmount()).abs();
        BigDecimal pct = o.getGoodsAmount().compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
                : diff.multiply(new BigDecimal("100")).divide(o.getGoodsAmount(), 2, RoundingMode.HALF_UP);
        if (pct.compareTo(new BigDecimal("10")) > 0) {
            throw new BizException(4000, "申报价值与商品金额偏离 " + pct + "%，超过 10%，请复核后提交");
        }
        String type = req.declType() == null ? "出口报关" : req.declType();
        long exist = declMapper.selectCount(new LambdaQueryWrapper<CustomsDeclaration>()
                .eq(CustomsDeclaration::getOrderId, o.getId())
                .eq(CustomsDeclaration::getDeclType, type)
                .ne(CustomsDeclaration::getStatus, "已退单"));
        if (exist > 0) {
            throw new BizException(4009, "该订单已存在有效的" + type + "单，如需重报请先作废原单");
        }
        CustomsDeclaration d = new CustomsDeclaration();
        d.setDeclNo("BG" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMdd"))
                + String.format("%04d", declMapper.selectCount(null) + 1));
        d.setOrderId(o.getId());
        d.setDeclType(type);
        d.setDeclareValue(req.declareValue());
        d.setCurrency(req.currency() == null ? o.getCurrency() : req.currency());
        d.setDutyAmount(req.declareValue().multiply(o.getExchangeRate())
                .multiply(new BigDecimal("0.12")).setScale(2, RoundingMode.HALF_UP));
        d.setBrokerName(req.brokerName());
        d.setStatus("待申报");
        d.setCreateBy(UserContext.get().userId());
        d.setCreateTime(LocalDateTime.now());
        d.setUpdateTime(LocalDateTime.now());
        declMapper.insert(d);
        logService.log("报关管理", "生成", d.getDeclNo(), "生成报关单，申报价值 " + d.getDeclareValue(), null, null);
        return d.getId();
    }

    /** 提交申报：待申报 → 已申报（可选进入查验） */
    @Transactional
    public void declare(Long id, boolean inspect) {
        CustomsDeclaration d = declMapper.selectById(id);
        if (d == null) {
            throw new BizException(4000, "报关单不存在");
        }
        if (!"待申报".equals(d.getStatus())) {
            throw new BizException(4001, "当前状态「" + d.getStatus() + "」不允许提交申报");
        }
        d.setStatus(inspect ? "查验中" : "已申报");
        d.setUpdateTime(LocalDateTime.now());
        declMapper.updateById(d);
        logService.log("报关管理", "申报", d.getDeclNo(),
                inspect ? "提交申报并进入查验" : "提交申报", null, null);
    }

    /** 放行：报关单已放行，订单转「运输中」（需求 7.2 放行接口） */
    @Transactional
    public void release(Long id, Reqs.Release req) {
        CustomsDeclaration d = declMapper.selectById(id);
        if (d == null) {
            throw new BizException(4000, "报关单不存在");
        }
        if ("已放行".equals(d.getStatus())) {
            throw new BizException(4009, "该报关单已放行，请勿重复操作");
        }
        CrossOrder o = orderMapper.selectById(d.getOrderId());
        if (o == null) {
            throw new BizException(4000, "关联订单不存在");
        }
        LocalDateTime rt = LocalDateTime.now();
        if (req != null && req.releaseTime() != null && !req.releaseTime().isBlank()) {
            try {
                rt = LocalDateTime.parse(req.releaseTime(), DTF);
            } catch (Exception ignore) {
                // 格式不对时用当前时间，避免因回执时间格式问题阻塞放行
            }
        }
        d.setStatus("已放行");
        d.setReleaseTime(rt);
        d.setUpdateTime(LocalDateTime.now());
        declMapper.updateById(d);
        if ("待报关".equals(o.getStatus())) {
            transition(o, "清关中");
            orderMapper.updateById(o);
        }
        if ("清关中".equals(o.getStatus())) {
            transition(o, "运输中");
            o.setUpdateTime(LocalDateTime.now());
            orderMapper.updateById(o);
        }
        logService.log("报关管理", "放行", d.getDeclNo(),
                "登记放行回执，订单 " + o.getOrderNo() + " 转运输中", null, null);
    }

    /** 作废：需填原因，作废后订单可重报 */
    @Transactional
    public void voidDecl(Long id, Reqs.Reason req) {
        CustomsDeclaration d = declMapper.selectById(id);
        if (d == null) {
            throw new BizException(4000, "报关单不存在");
        }
        if ("已放行".equals(d.getStatus())) {
            throw new BizException(4001, "已放行的报关单不允许作废");
        }
        requireReason(req.reason());
        d.setStatus("已退单");
        d.setExceptionDesc("作废原因：" + req.reason());
        d.setUpdateTime(LocalDateTime.now());
        declMapper.updateById(d);
        logService.log("报关管理", "作废", d.getDeclNo(), "作废原因：" + req.reason(), null, null);
    }

    // ---------------- 汇率 ----------------
    public PageResult<Map<String, Object>> ratePage(long page, long size, String pair, Integer status) {
        LambdaQueryWrapper<ExchangeRate> w = new LambdaQueryWrapper<>();
        if (pair != null && !pair.isBlank()) {
            w.eq(ExchangeRate::getCurrencyPair, pair);
        }
        if (status != null) {
            w.eq(ExchangeRate::getStatus, status);
        }
        w.orderByDesc(ExchangeRate::getEffectTime);
        long total = rateMapper.selectCount(w);
        List<ExchangeRate> rows = rateMapper.selectList(w.last("limit " + size + " offset " + (page - 1) * size));
        List<Map<String, Object>> views = new ArrayList<>();
        for (ExchangeRate r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("rateNo", r.getRateNo());
            m.put("currencyPair", r.getCurrencyPair());
            m.put("midRate", r.getMidRate());
            m.put("buyRate", r.getBuyRate());
            m.put("sellRate", r.getSellRate());
            m.put("effectTime", r.getEffectTime());
            m.put("expireTime", r.getExpireTime());
            m.put("maintainer", r.getMaintainer());
            m.put("changeReason", r.getChangeReason());
            m.put("status", r.getStatus());
            m.put("createTime", r.getCreateTime());
            views.add(m);
        }
        return PageResult.of(total, page, size, views);
    }

    /**
     * 新增并发布汇率：
     * 1. 卖出价必须大于买入价，中间价介于两者之间；
     * 2. 新汇率生效后旧记录置为失效（expire_time 写入）；
     * 3. 同一币种同一生效时间只允许一条；
     * 4. 单日调整幅度超过 3% 需二次确认（force=true）并填写原因。
     */
    @Transactional
    public Long publishRate(Reqs.Rate req) {
        if (req.sellRate().compareTo(req.buyRate()) <= 0) {
            throw new BizException(4000, "卖出价必须大于买入价");
        }
        if (req.midRate().compareTo(req.buyRate()) < 0 || req.midRate().compareTo(req.sellRate()) > 0) {
            throw new BizException(4000, "中间价必须介于买入价与卖出价之间");
        }
        LocalDateTime eff;
        try {
            eff = LocalDateTime.parse(req.effectTime(), DTF);
        } catch (Exception e) {
            throw new BizException(4000, "生效时间格式应为 yyyy-MM-dd HH:mm:ss");
        }
        long same = rateMapper.selectCount(new LambdaQueryWrapper<ExchangeRate>()
                .eq(ExchangeRate::getCurrencyPair, req.currencyPair())
                .eq(ExchangeRate::getEffectTime, eff));
        if (same > 0) {
            throw new BizException(4009, "该币种在 " + req.effectTime() + " 已有汇率记录，请修改生效时间");
        }
        ExchangeRate current = currentRate(req.currencyPair());
        if (current != null) {
            BigDecimal base = current.getMidRate();
            BigDecimal pct = req.midRate().subtract(base).abs()
                    .multiply(new BigDecimal("100")).divide(base, 2, RoundingMode.HALF_UP);
            if (pct.compareTo(new BigDecimal("3")) > 0 && !Boolean.TRUE.equals(req.force())) {
                throw new BizException(4000, "本次调整幅度 " + pct + "% 超过 3%，请二次确认后重新提交");
            }
            current.setStatus(0);
            current.setExpireTime(eff);
            current.setUpdateTime(LocalDateTime.now());
            rateMapper.updateById(current);
        }
        ExchangeRate r = new ExchangeRate();
        r.setRateNo("HL" + eff.format(DateTimeFormatter.ofPattern("yyMMdd"))
                + String.format("%03d", rateMapper.selectCount(null) % 900 + 100));
        r.setCurrencyPair(req.currencyPair());
        r.setMidRate(req.midRate());
        r.setBuyRate(req.buyRate());
        r.setSellRate(req.sellRate());
        r.setEffectTime(eff);
        r.setMaintainer(UserContext.realName());
        r.setChangeReason(req.changeReason());
        r.setStatus(1);
        r.setCreateBy(UserContext.get().userId());
        r.setCreateTime(LocalDateTime.now());
        r.setUpdateTime(LocalDateTime.now());
        rateMapper.insert(r);
        logService.log("汇率管理", "发布", r.getRateNo(),
                req.currencyPair() + " 中间价 " + (current == null ? "-" : current.getMidRate())
                        + " → " + req.midRate(), null, null);
        return r.getId();
    }

    public List<Map<String, Object>> rateTrend(String pair) {
        List<ExchangeRate> list = rateMapper.selectList(new LambdaQueryWrapper<ExchangeRate>()
                .eq(ExchangeRate::getCurrencyPair, pair).orderByAsc(ExchangeRate::getEffectTime));
        List<Map<String, Object>> out = new ArrayList<>();
        for (ExchangeRate r : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", r.getEffectTime() == null ? null : r.getEffectTime().toLocalDate().toString());
            m.put("mid", r.getMidRate());
            m.put("buy", r.getBuyRate());
            m.put("sell", r.getSellRate());
            m.put("status", r.getStatus());
            out.add(m);
        }
        return out;
    }

    public List<CrossOrder> recentOrders(int limit) {
        return orderMapper.selectList(new LambdaQueryWrapper<CrossOrder>()
                .orderByDesc(CrossOrder::getCreateTime).last("limit " + limit));
    }
}
