package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 
 * 表 risk_correction，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("risk_correction")
public class RiskCorrection {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long snapshotId;

    private Long orderId;

    private String beforeLevel;

    private Integer beforeScore;

    private String afterLevel;

    private Integer afterScore;

    /** 不少于5字 */
    private String reason;

    private Long operId;

    private String operName;

    private LocalDateTime createTime;

    private Integer deleted;
}
