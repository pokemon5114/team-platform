package com.competition.team.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** 更新任务请求(字段可选) */
public record UpdateTaskRequest(
        @Size(max = 200) String title,
        String description,
        @Size(max = 2000) String outcome,
        Long milestoneId,
        /** 前置任务;传 null 表示清除依赖 */
        Long dependOnId,
        @Min(1) @Max(3) Integer priority,
        LocalDateTime deadline,
        @Pattern(regexp = "TODO|IN_PROGRESS|DONE", message = "任务状态不合法") String status) {
}
