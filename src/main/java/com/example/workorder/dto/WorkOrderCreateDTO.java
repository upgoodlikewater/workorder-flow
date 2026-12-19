package com.example.workorder.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建工单请求参数。
 */
@Data
public class WorkOrderCreateDTO {

    @NotBlank(message = "标题不能为空")
    @Size(max = 128, message = "标题长度不能超过 128")
    private String title;

    @Size(max = 1000, message = "描述长度不能超过 1000")
    private String content;

    /** 优先级：LOW / MEDIUM / HIGH，不传默认 MEDIUM */
    @Pattern(regexp = "LOW|MEDIUM|HIGH", message = "优先级只能是 LOW/MEDIUM/HIGH")
    private String priority;

    /** 多少分钟内未处理则超时关闭，1~10080 分钟，不传默认 120 */
    @Min(value = 1, message = "超时时间至少 1 分钟")
    @Max(value = 10080, message = "超时时间最多 7 天")
    private Integer timeoutMinutes;
}
