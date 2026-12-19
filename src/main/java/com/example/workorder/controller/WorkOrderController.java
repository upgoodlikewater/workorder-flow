package com.example.workorder.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.workorder.common.R;
import com.example.workorder.dto.WorkOrderActionDTO;
import com.example.workorder.dto.WorkOrderCreateDTO;
import com.example.workorder.dto.WorkOrderUpdateDTO;
import com.example.workorder.entity.WorkOrder;
import com.example.workorder.service.WorkOrderService;
import com.example.workorder.vo.WorkOrderDetailVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 工单流转接口。
 *
 * <p>角色：ADMIN 全部；AGENT 可建单/接单/解决/关闭；VIEWER 只读。</p>
 */
@Validated
@Tag(name = "工单管理")
@RestController
@RequestMapping("/workorders")
@RequiredArgsConstructor
public class WorkOrderController {

    private final WorkOrderService orderService;

    @Operation(summary = "工单分页列表")
    @GetMapping
    public R<IPage<WorkOrder>> page(
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "pageNum 必须大于等于 1") int pageNum,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "pageSize 必须大于等于 1")
            @Max(value = 100, message = "pageSize 不能超过 100") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String keyword) {
        return R.ok(orderService.page(pageNum, pageSize, status, priority, keyword));
    }

    @Operation(summary = "各状态数量统计")
    @GetMapping("/stats")
    public R<Map<String, Long>> stats() {
        return R.ok(orderService.stats());
    }

    @Operation(summary = "工单详情（含流转记录）")
    @GetMapping("/{id}")
    public R<WorkOrderDetailVO> detail(@PathVariable Long id) {
        return R.ok(orderService.detail(id));
    }

    @Operation(summary = "创建工单（幂等：同一 X-Request-Id 只创建一次，重复请求返回同一张工单）")
    @SaCheckRole(value = {"ADMIN", "AGENT"}, mode = SaMode.OR)
    @PostMapping
    public R<WorkOrder> create(@RequestHeader("X-Request-Id") String requestId,
                               @Valid @RequestBody WorkOrderCreateDTO dto) {
        return R.ok(orderService.create(dto, requestId));
    }

    @Operation(summary = "修改工单基础信息（仅待处理/处理中）")
    @SaCheckRole(value = {"ADMIN", "AGENT"}, mode = SaMode.OR)
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody WorkOrderUpdateDTO dto) {
        orderService.update(id, dto);
        return R.ok();
    }

    @Operation(summary = "接单：待处理 -> 处理中")
    @SaCheckRole(value = {"ADMIN", "AGENT"}, mode = SaMode.OR)
    @PostMapping("/{id}/start")
    public R<Void> start(@PathVariable Long id,
                         @Valid @RequestBody(required = false) WorkOrderActionDTO dto) {
        orderService.start(id, dto == null ? null : dto.getRemark());
        return R.ok();
    }

    @Operation(summary = "解决：处理中 -> 已解决")
    @SaCheckRole(value = {"ADMIN", "AGENT"}, mode = SaMode.OR)
    @PostMapping("/{id}/resolve")
    public R<Void> resolve(@PathVariable Long id,
                           @Valid @RequestBody(required = false) WorkOrderActionDTO dto) {
        orderService.resolve(id, dto == null ? null : dto.getRemark());
        return R.ok();
    }

    @Operation(summary = "关闭：任意非终态 -> 已关闭")
    @SaCheckRole(value = {"ADMIN", "AGENT"}, mode = SaMode.OR)
    @PostMapping("/{id}/close")
    public R<Void> close(@PathVariable Long id,
                         @Valid @RequestBody(required = false) WorkOrderActionDTO dto) {
        orderService.close(id, dto == null ? null : dto.getRemark());
        return R.ok();
    }

    @Operation(summary = "删除工单（仅 ADMIN，且只能删已关闭的）")
    @SaCheckRole("ADMIN")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        orderService.delete(id);
        return R.ok();
    }
}
