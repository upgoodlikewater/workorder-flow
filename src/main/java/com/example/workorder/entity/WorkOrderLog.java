package com.example.workorder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单流转记录（每次状态变更追加一条，和状态变更在同一个事务里）。
 */
@Data
@TableName("work_order_log")
public class WorkOrderLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    /** CREATE / START / RESOLVE / CLOSE / TIMEOUT / UPDATE */
    private String action;

    private String fromStatus;

    private String toStatus;

    private String remark;

    /** 操作人 ID，0 表示系统 */
    private Long operatorId;

    private String operatorName;

    private LocalDateTime createdAt;
}
