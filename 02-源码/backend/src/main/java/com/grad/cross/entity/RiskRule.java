package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 
 * 表 risk_rule，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("risk_rule")
public class RiskRule {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则版本号 */
    private String ruleVersion;

    /** 汇率波动权重 */
    private BigDecimal rateWeight;

    /** 航线时效权重 */
    private BigDecimal routeWeight;

    /** 清关时长权重 */
    private BigDecimal clearWeight;

    /** 库存分布权重 */
    private BigDecimal stockWeight;

    /** 退件率权重 */
    private BigDecimal returnWeight;

    private Integer aMax;

    private Integer bMax;

    private Integer cMax;

    private LocalDateTime effectTime;

    /** 1生效 0历史 */
    private Integer status;

    private String remark;

    private Long createBy;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer deleted;
}
