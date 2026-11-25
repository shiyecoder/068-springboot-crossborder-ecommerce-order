package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 主键
 * 表 oversea_warehouse，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("oversea_warehouse")
public class OverseaWarehouse {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则 WH+国家码+3位序号，全局唯一 */
    private String warehouseNo;

    /** 如 洛杉矶一号仓 */
    private String name;

    /** 二字码 US/GB/DE/JP/AU */
    private String countryCode;

    /** 英文城市名，与承运商系统一致 */
    private String city;

    /** 自营/第三方/平台仓 */
    private String warehouseType;

    /** 单位立方米，0.01至99999.99 */
    private BigDecimal availableVolume;

    /** 不得大于可用库容 */
    private BigDecimal usedVolume;

    /** 仓库对接人姓名 */
    private String contactName;

    /** 含国际区号，仅内部可见 */
    private String contactPhone;

    /** 1启用 0停用 */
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
