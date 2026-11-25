package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 主键
 * 表 warehouse_stock，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("warehouse_stock")
public class WarehouseStock {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则 KC+仓库码+4位序号，全局唯一 */
    private String stockNo;

    /** 关联 oversea_warehouse.id */
    private Long warehouseId;

    /** 关联 cross_sku.id，同仓同SKU唯一 */
    private Long skuId;

    /** 0至99999，出库时扣减 */
    private Integer onhandQty;

    /** 待出库订单锁定量，不得超过在库数量 */
    private Integer lockedQty;

    /** 到仓确认前不计入可售 */
    private Integer transitQty;

    /** 低于该值进入补货提醒 */
    private Integer safeQty;

    /** 到仓确认时更新 */
    private LocalDate lastSupplyDate;

    /** 1正常 0冻结 */
    private Integer status;

    /** 关联 sys_user.id */
    private Long createBy;

    /** 记录创建时间 */
    private LocalDateTime createTime;

    /** 关联 sys_user.id */
    private Long updateBy;

    /** 更新时自动刷新 */
    private LocalDateTime updateTime;

    /** 0正常 1删除，查询默认过滤 */
    private Integer deleted;

    /** 乐观锁，更新时校验并加1 */
    private Integer version;
}
