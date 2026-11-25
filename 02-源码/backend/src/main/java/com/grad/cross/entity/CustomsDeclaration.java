package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 主键
 * 表 customs_declaration，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("customs_declaration")
public class CustomsDeclaration {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则 BG+yyMMdd+4位序号，全局唯一 */
    private String declNo;

    /** 关联 cross_order.id */
    private Long orderId;

    /** 出口报关/进口清关/退运报关 */
    private String declType;

    /** 不得为0，与商品金额偏离不超过10% */
    private BigDecimal declareValue;

    /** USD/EUR/GBP/JPY */
    private String currency;

    /** 人民币，按申报价值与税率计算 */
    private BigDecimal dutyAmount;

    /** 从报关行字典选择 */
    private String brokerName;

    /** 报关行回执写入，未放行不得出库 */
    private LocalDateTime releaseTime;

    /** 待申报/已申报/查验中/已放行/已退单 */
    private String status;

    /** 查验不通过或退单时必填 */
    private String exceptionDesc;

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
