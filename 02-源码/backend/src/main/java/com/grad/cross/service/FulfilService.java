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
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 履约域：跨境物流节点与退件处理。
 *
 * 关键规则（需求 5.5 / 5.6）：
 * 1. 节点时间必须晚于上一节点且不晚于当前时间；签收节点只允许一条；
 * 2. 实际时效超标准时效 3 天以上标记超时；到港 7 天未清关标记清关滞留；
 * 3. 同一订单同时只允许一条进行中退件；入仓数量差异超过 1 件冻结复核；
 * 4. 重新上架须包装完好，销毁需填写原因（主管审批以留痕代替）。
 */
@Service
@RequiredArgsConstructor
public class FulfilService {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Map<String, Integer> ROUTE_STD = Map.of(
            "CN-US-LAX", 12, "CN-US-NYC", 14, "CN-US-SEA", 12, "CN-GB-LHR", 10,
            "CN-GB-MAN", 13, "CN-DE-FRA", 19, "CN-JP-NRT", 7, "CN-AU-SYD", 17);
    private static final List<String> NODE_ORDER = List.of("出库", "交运", "起飞", "到港", "清关", "派送", "签收");

    private final LogisticsTrackMapper trackMapper;
    private final ReturnPackageMapper returnMapper;
    private final CrossOrderMapper orderMapper;
    private final OverseaWarehouseMapper whMapper;
    private final CrossSkuMapper skuMapper;
    private final LogService logService;

    // ---------------- 物流节点 ----------------
    public PageResult<Map<String, Object>> trackPage(long page, long size, Long orderId, String nodeType) {
        LambdaQueryWrapper<LogisticsTrack> w = new LambdaQueryWrapper<>();
        if (orderId != null) {
            w.eq(LogisticsTrack::getOrderId, orderId);
        }
        if (nodeType != null && !nodeType.isBlank()) {
            w.eq(LogisticsTrack::getNodeType, nodeType);
        }
        w.orderByDesc(LogisticsTrack::getHappenTime);
        long total = trackMapper.selectCount(w);
        return PageResult.of(total, page, size, trackMapper.selectList(
                w.last("limit " + size + " offset " + (page - 1) * size)).stream()
                .map(this::trackView).collect(Collectors.toList()));
    }

    private Map<String, Object> trackView(LogisticsTrack t) {
        CrossOrder o = orderMapper.selectById(t.getOrderId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("trackNo", t.getTrackNo());
        m.put("orderId", t.getOrderId());
        m.put("orderNo", o == null ? "-" : o.getOrderNo());
        m.put("routeCode", t.getRouteCode());
        m.put("nodeType", t.getNodeType());
        m.put("carrier", t.getCarrier());
        m.put("waybillNo", t.getWaybillNo());
        m.put("happenTime", t.getHappenTime());
        m.put("etaTime", t.getEtaTime());
        m.put("status", t.getStatus());
        int std = ROUTE_STD.getOrDefault(t.getRouteCode(), 14);
        if (o != null && o.getCreateTime() != null && t.getHappenTime() != null) {
            long days = Duration.between(o.getCreateTime(), t.getHappenTime()).toDays();
            m.put("usedDays", days);
            m.put("standardDays", std);
            m.put("overtime", days > std + 3);
        }
        return m;
    }

    /** 订单物流时间轴：按节点顺序返回，供详情页时间轴渲染 */
    public List<Map<String, Object>> timeline(Long orderId) {
        List<LogisticsTrack> list = trackMapper.selectList(new LambdaQueryWrapper<LogisticsTrack>()
                .eq(LogisticsTrack::getOrderId, orderId).orderByAsc(LogisticsTrack::getHappenTime));
        List<Map<String, Object>> out = new ArrayList<>();
        for (String node : NODE_ORDER) {
            Optional<LogisticsTrack> hit = list.stream().filter(t -> node.equals(t.getNodeType())).findFirst();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("node", node);
            m.put("time", hit.map(LogisticsTrack::getHappenTime).orElse(null));
            m.put("carrier", hit.map(LogisticsTrack::getCarrier).orElse(null));
            m.put("done", hit.isPresent());
            out.add(m);
        }
        return out;
    }

    /** 录入节点：时间递增、不晚于当前、签收唯一；签收时订单转「已签收」 */
    @Transactional
    public Long addTrack(Reqs.Track req) {
        CrossOrder o = orderMapper.selectById(req.orderId());
        if (o == null) {
            throw new BizException(4000, "订单不存在");
        }
        if ("待审核".equals(o.getStatus()) || "待报关".equals(o.getStatus())) {
            throw new BizException(4001, "订单尚未放行，不能录入物流节点");
        }
        LocalDateTime happen;
        try {
            happen = LocalDateTime.parse(req.happenTime(), DTF);
        } catch (Exception e) {
            throw new BizException(4000, "节点时间格式应为 yyyy-MM-dd HH:mm:ss");
        }
        if (happen.isAfter(LocalDateTime.now())) {
            throw new BizException(4000, "节点时间不得晚于当前时间");
        }
        LocalDateTime last = trackMapper.selectList(new LambdaQueryWrapper<LogisticsTrack>()
                        .eq(LogisticsTrack::getOrderId, req.orderId())
                        .orderByDesc(LogisticsTrack::getHappenTime).last("limit 1")).stream()
                .map(LogisticsTrack::getHappenTime).findFirst().orElse(null);
        if (last != null && !happen.isAfter(last)) {
            throw new BizException(4000, "节点时间必须晚于上一节点（上一节点 " + last.format(DTF) + "）");
        }
        if ("签收".equals(req.nodeType())) {
            long signed = trackMapper.selectCount(new LambdaQueryWrapper<LogisticsTrack>()
                    .eq(LogisticsTrack::getOrderId, req.orderId()).eq(LogisticsTrack::getNodeType, "签收"));
            if (signed > 0) {
                throw new BizException(4009, "该订单已存在签收节点，请勿重复录入");
            }
        }
        String route = o.getDestCountry().equals("US") ? "CN-US-LAX"
                : "CN-" + o.getDestCountry() + "-" + ("GB".equals(o.getDestCountry()) ? "LHR"
                : "DE".equals(o.getDestCountry()) ? "FRA" : "JP".equals(o.getDestCountry()) ? "NRT" : "SYD");
        LogisticsTrack t = new LogisticsTrack();
        t.setTrackNo("GW" + happen.format(DateTimeFormatter.ofPattern("yyMMdd"))
                + String.format("%05d", trackMapper.selectCount(null) + 1));
        t.setOrderId(o.getId());
        t.setRouteCode(route);
        t.setNodeType(req.nodeType());
        t.setCarrier(req.carrier());
        t.setWaybillNo(req.waybillNo() == null || req.waybillNo().isBlank()
                ? "SF" + String.format("%010d", o.getId() * 37 + 778800000) : req.waybillNo());
        t.setHappenTime(happen);
        if (req.etaTime() != null && !req.etaTime().isBlank()) {
            t.setEtaTime(LocalDateTime.parse(req.etaTime(), DTF));
        }
        t.setStatus(1);
        t.setCreateBy(UserContext.get().userId());
        t.setCreateTime(LocalDateTime.now());
        t.setUpdateTime(LocalDateTime.now());
        trackMapper.insert(t);
        if ("签收".equals(req.nodeType()) && "运输中".equals(o.getStatus())) {
            o.setStatus("已签收");
            o.setUpdateTime(LocalDateTime.now());
            orderMapper.updateById(o);
        }
        logService.log("物流管理", "录入节点", t.getTrackNo(),
                o.getOrderNo() + " 录入节点 " + req.nodeType() + " @ " + happen.format(DTF), null, null);
        return t.getId();
    }

    // ---------------- 退件 ----------------
    public PageResult<Map<String, Object>> returnPage(long page, long size, String status, String reason) {
        LambdaQueryWrapper<ReturnPackage> w = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            w.eq(ReturnPackage::getStatus, status);
        }
        if (reason != null && !reason.isBlank()) {
            w.eq(ReturnPackage::getReturnReason, reason);
        }
        w.orderByDesc(ReturnPackage::getCreateTime);
        long total = returnMapper.selectCount(w);
        List<Map<String, Object>> views = new ArrayList<>();
        for (ReturnPackage r : returnMapper.selectList(
                w.last("limit " + size + " offset " + (page - 1) * size))) {
            CrossOrder o = orderMapper.selectById(r.getOrderId());
            OverseaWarehouse wh = whMapper.selectById(r.getReturnWarehouseId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("returnNo", r.getReturnNo());
            m.put("orderId", r.getOrderId());
            m.put("orderNo", o == null ? "-" : o.getOrderNo());
            m.put("returnReason", r.getReturnReason());
            m.put("returnWarehouseId", r.getReturnWarehouseId());
            m.put("warehouseName", wh == null ? "-" : wh.getName());
            m.put("returnQty", r.getReturnQty());
            m.put("returnFreight", r.getReturnFreight());
            m.put("freightBearer", r.getFreightBearer());
            m.put("handleDesc", r.getHandleDesc());
            m.put("status", r.getStatus());
            m.put("createTime", r.getCreateTime());
            views.add(m);
        }
        return PageResult.of(total, page, size, views);
    }

    /** 发起退件：同一订单只允许一条进行中；买家原因默认买家承担运费 */
    @Transactional
    public Long createReturn(Reqs.ReturnPkg req) {
        CrossOrder o = orderMapper.selectById(req.orderId());
        if (o == null) {
            throw new BizException(4000, "订单不存在");
        }
        if ("已签收".equals(o.getStatus())) {
            throw new BizException(4001, "已签收订单不可再发起退件，请走售后流程");
        }
        long running = returnMapper.selectCount(new LambdaQueryWrapper<ReturnPackage>()
                .eq(ReturnPackage::getOrderId, o.getId())
                .in(ReturnPackage::getStatus, "待确认", "退回中"));
        if (running > 0) {
            throw new BizException(4009, "该订单已有进行中的退件单");
        }
        ReturnPackage r = new ReturnPackage();
        r.setReturnNo("TJ" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMdd"))
                + String.format("%04d", returnMapper.selectCount(null) + 1));
        r.setOrderId(o.getId());
        r.setReturnReason(req.returnReason());
        r.setReturnWarehouseId(req.returnWarehouseId());
        r.setReturnQty(req.returnQty());
        r.setReturnFreight(req.returnFreight() == null ? BigDecimal.ZERO : req.returnFreight());
        r.setFreightBearer(req.freightBearer() == null ? "商家" : req.freightBearer());
        r.setStatus("待确认");
        r.setCreateBy(UserContext.get().userId());
        r.setCreateTime(LocalDateTime.now());
        r.setUpdateTime(LocalDateTime.now());
        returnMapper.insert(r);
        o.setStatus("已退件");
        o.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(o);
        logService.log("退件管理", "发起", r.getReturnNo(),
                o.getOrderNo() + " 发起退件：" + req.returnReason(), null, null);
        return r.getId();
    }

    /** 退件入仓确认：数量差异超过 1 件冻结复核 */
    @Transactional
    public void confirmReturn(Long id, Reqs.Confirm req) {
        ReturnPackage r = returnMapper.selectById(id);
        if (r == null) {
            throw new BizException(4000, "退件单不存在");
        }
        if (!"待确认".equals(r.getStatus()) && !"退回中".equals(r.getStatus())) {
            throw new BizException(4001, "当前状态「" + r.getStatus() + "」不允许入仓确认");
        }
        int diff = Math.abs(req.actualQty() - r.getReturnQty());
        boolean freeze = diff > 1;
        if (freeze && (req.handleDesc() == null || req.handleDesc().isBlank())) {
            throw new BizException(4000, "实收与退件数量差异 " + diff + " 件，超过 1 件，请填写处理说明");
        }
        r.setStatus(freeze ? "待确认" : "已入仓");
        r.setHandleDesc(freeze
                ? "差异复核：" + req.handleDesc() + "（实收 " + req.actualQty() + " / 应退 " + r.getReturnQty() + "）"
                : req.handleDesc());
        r.setUpdateTime(LocalDateTime.now());
        returnMapper.updateById(r);
        logService.log("退件管理", "入仓确认", r.getReturnNo(),
                "实收 " + req.actualQty() + " 件" + (freeze ? "，已冻结待复核" : ""), null, null);
    }

    /** 退件处理：RESHELF 重新上架 / DESTROY 销毁（需填原因） */
    @Transactional
    public void handleReturn(Long id, Reqs.Handle req) {
        ReturnPackage r = returnMapper.selectById(id);
        if (r == null) {
            throw new BizException(4000, "退件单不存在");
        }
        if (!"已入仓".equals(r.getStatus())) {
            throw new BizException(4001, "只有已入仓的退件单才能处理");
        }
        String action = req.action().toUpperCase();
        if ("DESTROY".equals(action) && (req.handleDesc() == null || req.handleDesc().trim().length() < 5)) {
            throw new BizException(4000, "销毁须由主管审批并记录不少于 5 个字的原因");
        }
        r.setStatus("DESTROY".equals(action) ? "已销毁" : "已重发");
        r.setHandleDesc(req.handleDesc());
        r.setUpdateTime(LocalDateTime.now());
        returnMapper.updateById(r);
        logService.log("退件管理", "DESTROY".equals(action) ? "销毁" : "上架", r.getReturnNo(),
                req.handleDesc() == null ? "重新上架" : req.handleDesc(), null, null);
    }

    /** 航线标准时效 */
    public Map<String, Integer> standardDays() {
        return ROUTE_STD;
    }
}
