package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 主键
 * 表 cross_sku，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("cross_sku")
public class CrossSku {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则 CB+品类码+5位序号，全局唯一 */
    private String skuNo;

    /** 4至40字，与报关品名保持可对应 */
    private String nameCn;

    /** 仅字母数字与空格，用于海外仓与报关 */
    private String nameEn;

    /** 10位数字，须存在于商品编码字典 */
    private String hsCode;

    /** 3C数码/家居/服饰/美妆/户外 */
    private String categoryCode;

    /** 美元申报价，0.01至9999.99 */
    private BigDecimal declarePrice;

    /** 人民币含税价，不得低于申报价折算值 */
    private BigDecimal salePrice;

    /** 1至30000克，用于运费与时效计算 */
    private Integer weightGram;

    /** 无电池/内置锂电/配套锂电 */
    private String batteryType;

    /** 1需走特殊航线，含锂电必须为1 */
    private Integer specialRoute;

    /** 1在售 0停用 2待完善 */
    private Integer status;

    /** 相对路径，禁止外链 */
    private String coverUrl;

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
