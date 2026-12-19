package com.example.workorder.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 状态操作（接单 / 解决 / 关闭）的请求体，备注可选。
 */
@Data
public class WorkOrderActionDTO {

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;
}
