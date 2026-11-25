package com.grad.cross.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 主键
 * 表 logistics_track，字段由 sql/init.sql 解析生成，与 DDL 保持一致。
 */
@Data
@TableName("logistics_track")
public class LogisticsTrack {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则 GW+yyMMdd+5位序号，全局唯一 */
    private String trackNo;

    /** 关联 cross_order.id */
    private Long orderId;

    /** 如 CN-US-LAX，取自航线字典 */
    private String routeCode;

    /** 出库/交运/起飞/到港/清关/派送/签收 */
    private String nodeType;

    /** 从承运商字典选择 */
    private String carrier;

    /** 与订单发货单号一致 */
    private String waybillNo;

    /** 必须晚于上一节点且不晚于当前时间 */
    private LocalDateTime happenTime;

    /** 承运商给定时写入，用于超时判断 */
    private LocalDateTime etaTime;

    /** 1有效 0已作废 */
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
