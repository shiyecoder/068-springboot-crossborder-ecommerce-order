package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 主键
 * 表 cross_order，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("cross_order")
public class CrossOrder {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则 KJ+yyMMdd+6位序号，全局唯一 */
    private String orderNo;

    /** 关联 sys_user.id */
    private Long buyerId;

    /** 二字码，须与发货仓国家一致或支持直邮 */
    private String destCountry;

    /** USD/EUR/GBP/JPY，须存在生效汇率 */
    private String currency;

    /** 外币金额，按销售价折算 */
    private BigDecimal goodsAmount;

    /** 按重量与航线计算，外币记账 */
    private BigDecimal freight;

    /** 下单时从 exchange_rate 取值，后续不随调整变化 */
    private BigDecimal exchangeRate;

    /** 等于商品金额加运费乘汇率快照 */
    private BigDecimal settlementCny;

    /** 审核通过时写入，关联 oversea_warehouse.id */
    private Long warehouseId;

    /** 空运/海运/铁运/专线 */
    private String shipType;

    /** 待审核/待报关/清关中/运输中/已签收/已退件 */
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
