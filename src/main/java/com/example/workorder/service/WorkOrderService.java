package com.example.workorder.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.workorder.dto.WorkOrderCreateDTO;
import com.example.workorder.dto.WorkOrderUpdateDTO;
import com.example.workorder.entity.WorkOrder;
import com.example.workorder.vo.WorkOrderDetailVO;

import java.util.Map;

/**
 * 工单流转服务。
 */
public interface WorkOrderService {

    IPage<WorkOrder> page(int pageNum, int pageSize, String status, String priority, String keyword);

    WorkOrderDetailVO detail(Long id);

    /**
     * 创建工单（幂等）：同一个 requestId 只会创建一张工单，重复请求返回同一张工单。
     */
    WorkOrder create(WorkOrderCreateDTO dto, String requestId);

    void update(Long id, WorkOrderUpdateDTO dto);

    void start(Long id, String remark);

    void resolve(Long id, String remark);

    void close(Long id, String remark);

    void delete(Long id);

    /** 超时关闭：定时任务调用，条件更新保证只关一次 */
    void timeoutClose(Long id);

    /** 各状态数量统计 */
    Map<String, Long> stats();
}
