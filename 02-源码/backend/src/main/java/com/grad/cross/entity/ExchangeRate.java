package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 主键
 * 表 exchange_rate，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("exchange_rate")
public class ExchangeRate {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则 HL+yyMMdd+3位序号，全局唯一 */
    private String rateNo;

    /** 如 USD/CNY，同一时间只能一条生效 */
    private String currencyPair;

    /** 介于买入价与卖出价之间 */
    private BigDecimal midRate;

    /** 银行买入价，0.0001至999.9999 */
    private BigDecimal buyRate;

    /** 必须大于买入价 */
    private BigDecimal sellRate;

    /** 不得早于维护时间 */
    private LocalDateTime effectTime;

    /** 新汇率生效时自动写入 */
    private LocalDateTime expireTime;

    /** 财务账号姓名 */
    private String maintainer;

    /** 不少于5字，超过3%调整时必填详细说明 */
    private String changeReason;

    /** 1生效 0已失效 */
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
