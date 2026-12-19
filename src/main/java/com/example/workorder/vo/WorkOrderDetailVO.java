package com.example.workorder.vo;

import com.example.workorder.entity.WorkOrder;
import com.example.workorder.entity.WorkOrderLog;
import lombok.Data;

import java.util.List;

/**
 * 工单详情 = 工单本身 + 流转记录。
 */
@Data
public class WorkOrderDetailVO {

    private WorkOrder order;

    private List<WorkOrderLog> logs;
}
