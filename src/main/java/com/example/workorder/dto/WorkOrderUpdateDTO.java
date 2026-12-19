package com.example.workorder.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改工单基础信息（PUT 全量更新：标题必填，其余按传入值覆盖）。
 * 只有 PENDING / PROCESSING 状态的工单可以修改。
 */
@Data
public class WorkOrderUpdateDTO {

    @NotBlank(message = "标题不能为空")
    @Size(max = 128, message = "标题长度不能超过 128")
    private String title;

    @Size(max = 1000, message = "描述长度不能超过 1000")
    private String content;

    @Pattern(regexp = "LOW|MEDIUM|HIGH", message = "优先级只能是 LOW/MEDIUM/HIGH")
    private String priority;
}
