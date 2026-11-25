package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 
 * 表 replenish_apply，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("replenish_apply")
public class ReplenishApply {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 补货申请单号 BH+yyMMdd+4位序号 */
    private String applyNo;

    /** 目标仓 */
    private Long warehouseId;

    /** SKU */
    private Long skuId;

    /** 申请补货数量 */
    private Integer qty;

    /** 预计到仓日期 */
    private LocalDate expectDate;

    /** 运输方式 */
    private String shipType;

    /** 待确认/在途/已到仓/差异复核/已取消 */
    private String status;

    /** 实收数量 */
    private Integer actualQty;

    /** 差异说明（超 5% 必填） */
    private String diffReason;

    private Long applyBy;

    private String applyName;

    /** 到仓确认时间 */
    private LocalDateTime arriveTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer deleted;
}
