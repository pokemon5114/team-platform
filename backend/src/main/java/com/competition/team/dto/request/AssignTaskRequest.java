package com.competition.team.dto.request;

import jakarta.validation.constraints.NotNull;

/** 分配任务请求 */
public record AssignTaskRequest(
        @NotNull(message = "负责人ID不能为空") Long assigneeId) {
}
