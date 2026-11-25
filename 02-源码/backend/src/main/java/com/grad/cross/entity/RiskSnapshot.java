package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 
 * 表 risk_snapshot，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("risk_snapshot")
public class RiskSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String snapshotNo;

    private Long orderId;

    private String ruleVersion;

    private Integer rateScore;

    private Integer routeScore;

    private Integer clearScore;

    private Integer stockScore;

    private Integer returnScore;

    private Integer totalScore;

    /** A/B/C/D */
    private String level;

    /** 建议 */
    private String advice;

    /** 输入快照 */
    private String inputJson;

    /** 缺失字段说明 */
    private String missingFields;

    private LocalDateTime createTime;

    private Integer deleted;
}
