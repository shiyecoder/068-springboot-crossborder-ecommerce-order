package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 主键
 * 表 return_package，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("return_package")
public class ReturnPackage {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则 TJ+yyMMdd+4位序号，全局唯一 */
    private String returnNo;

    /** 关联 cross_order.id，同一订单同时只允许一条进行中退件 */
    private Long orderId;

    /** 清关失败/买家拒收/地址不详/超时未清关 */
    private String returnReason;

    /** 关联 oversea_warehouse.id */
    private Long returnWarehouseId;

    /** 1至9999，不得超过订单件数 */
    private Integer returnQty;

    /** 人民币，0至9999.99 */
    private BigDecimal returnFreight;

    /** 商家/买家/承运商 */
    private String freightBearer;

    /** 差异复核或销毁时必填 */
    private String handleDesc;

    /** 待确认/退回中/已入仓/已重发/已销毁 */
    private String status;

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
