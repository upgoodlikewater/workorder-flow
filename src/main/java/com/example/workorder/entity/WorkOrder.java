package com.example.workorder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单实体。
 *
 * <p>status 存的是 {@code OrderStatus} 枚举名；version 用于乐观锁/条件更新。</p>
 */
@Data
@TableName("work_order")
public class WorkOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 工单号，唯一 */
    private String orderNo;

    private String title;

    private String content;

    /** LOW / MEDIUM / HIGH */
    private String priority;

    /** PENDING / PROCESSING / RESOLVED / CLOSED */
    private String status;

    /** 乐观锁版本号：每次状态变更 +1 */
    private Integer version;

    /** 超时时间：PENDING 超过这个时间会被定时任务自动关闭 */
    private LocalDateTime timeoutAt;

    private Long createdBy;

    private String createdByName;

    private LocalDateTime resolvedAt;

    private LocalDateTime closedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
