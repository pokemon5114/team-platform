package com.competition.team.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** 创建任务请求 */
public record CreateTaskRequest(
        @NotBlank(message = "任务标题不能为空") @Size(max = 200) String title,
        String description,
        Long milestoneId,
        Long assigneeId,
        /** 前置任务(可选,须属于同一项目) */
        Long dependOnId,
        @Min(1) @Max(3) Integer priority,
        LocalDateTime deadline) {
}
