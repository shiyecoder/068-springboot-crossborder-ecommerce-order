package com.grad.cross.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * 入参 DTO 集合：按需求 12 节「DTO 做入参校验」，一个业务动作一个 record。
 * 统一放在一个文件里便于对照接口清单，字段命名与前端表单一致。
 */
public class Reqs {

    /** 登录 */
    public record Login(@NotBlank(message = "账号不能为空") String username,
                        @NotBlank(message = "密码不能为空") String password) {
    }

    /** 商品 SKU 新增/修改 */
    public record Sku(@NotBlank String nameCn, @NotBlank String nameEn, @NotBlank String hsCode,
                      @NotBlank String categoryCode, @NotNull BigDecimal declarePrice,
                      @NotNull BigDecimal salePrice, @NotNull Integer weightGram,
                      String batteryType, Integer specialRoute, Integer status, String coverUrl) {
    }

    /** 订单审核：选择发货仓与物流方式，可选驳回 */
    public record Audit(Long warehouseId, String shipType,
                        @Size(max = 200, message = "原因不超过 200 字") String reason,
                        String targetStatus) {
    }

    /** 需要填写原因的动作（驳回、作废、销毁、人工修正等），文档要求 5-200 字 */
    public record Reason(@NotBlank @Size(min = 5, max = 200, message = "原因需 5 至 200 字") String reason) {
    }

    /** 海外仓档案 */
    public record Warehouse(@NotBlank String name, @NotBlank String countryCode, @NotBlank String city,
                            @NotBlank String warehouseType, @NotNull BigDecimal availableVolume,
                            BigDecimal usedVolume, @NotBlank String contactName,
                            @NotBlank String contactPhone, Integer status) {
    }

    /** 补货申请 */
    public record Replenish(@NotNull Integer qty, @NotBlank String expectDate, String shipType, String remark) {
    }

    /** 补货到仓确认 */
    public record Arrive(@NotNull Integer actualQty, String reason) {
    }

    /** 下单（门户或后台代下单） */
    public record Order(Long buyerId, @NotBlank String destCountry, @NotBlank String currency,
                        @NotNull BigDecimal goodsAmount, BigDecimal freight, String shipType) {
    }

    /** 生成报关单 */
    public record Customs(@NotNull Long orderId, String declType, @NotNull BigDecimal declareValue,
                          String currency, @NotBlank String brokerName) {
    }

    /** 报关放行回执 */
    public record Release(String releaseTime) {
    }

    /** 汇率维护 */
    public record Rate(@NotBlank String currencyPair, @NotNull BigDecimal midRate,
                       @NotNull BigDecimal buyRate, @NotNull BigDecimal sellRate,
                       @NotBlank String effectTime,
                       @NotBlank @Size(min = 5, max = 200, message = "变更原因需 5 至 200 字") String changeReason,
                       Boolean force) {
    }

    /** 物流节点录入 */
    public record Track(@NotNull Long orderId, @NotBlank String nodeType, @NotBlank String carrier,
                        String waybillNo, @NotBlank String happenTime, String etaTime, String remark) {
    }

    /** 发起退件 */
    public record ReturnPkg(@NotNull Long orderId, @NotBlank String returnReason,
                            @NotNull Long returnWarehouseId, @NotNull Integer returnQty,
                            BigDecimal returnFreight, String freightBearer) {
    }

    /** 退件入仓确认 */
    public record Confirm(@NotNull Integer actualQty, String handleDesc) {
    }

    /** 退件处理：RESHELF 重新上架 / DESTROY 销毁 */
    public record Handle(@NotBlank String action, String handleDesc) {
    }

    /** 评分规则新版本 */
    public record Rule(@NotNull BigDecimal rateWeight, @NotNull BigDecimal routeWeight,
                       @NotNull BigDecimal clearWeight, @NotNull BigDecimal stockWeight,
                       @NotNull BigDecimal returnWeight, Integer aMax, Integer bMax, Integer cMax,
                       String remark) {
    }

    /** 风险人工修正 */
    public record Correct(@NotBlank @Size(min = 5, max = 200, message = "修正原因需 5 至 200 字") String reason,
                          @NotBlank String level, Integer score) {
    }

    /** 个人资料 */
    public record Profile(String realName, String phone, String email, String avatar) {
    }

    /** 修改密码 */
    public record Password(@NotBlank String oldPassword,
                           @NotBlank @Size(min = 8, max = 20, message = "新密码 8-20 位") String newPassword) {
    }

    /** 系统用户新增/修改（新增时 password 必填） */
    public record SysUser(@NotBlank @Size(min = 3, max = 20, message = "账号 3-20 位") String username,
                          String password, @NotBlank String realName,
                          @NotBlank @Size(min = 11, max = 11, message = "手机号 11 位") String phone,
                          String email, String avatar, String deptName,
                          @NotNull Long roleId, Integer status, String remark) {
    }

    /** 角色新增/修改 */
    public record SysRole(@NotBlank String roleName, @NotBlank String roleCode,
                          @NotBlank String dataScope, Integer status, String remark) {
    }

    /** 菜单新增/修改 */
    public record SysMenu(@NotNull Long parentId, @NotBlank String menuName, String path,
                          String component, String perms, @NotBlank String type, String icon,
                          Integer sortNo, Integer visible, Integer status) {
    }

    /** 字典类型新增/修改 */
    public record DictType(@NotBlank String dictName, @NotBlank String dictType,
                           Integer status, String remark) {
    }

    /** 字典数据新增/修改 */
    public record DictData(@NotBlank String dictType, @NotBlank String dictLabel,
                           @NotBlank String dictCode, Integer sortNo, Integer status, String remark) {
    }

    /** 公告新增/修改 */
    public record Notice(@NotBlank String title, @NotBlank String content, Integer status) {
    }

    /** 通用启用/停用 */
    public record Status(@NotNull Integer status) {
    }
}
