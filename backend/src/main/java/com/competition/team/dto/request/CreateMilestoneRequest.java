package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** 创建里程碑请求 */
public record CreateMilestoneRequest(
        @NotBlank(message = "里程碑名称不能为空") @Size(max = 100) String name,
        String description,
        @NotNull(message = "截止日期不能为空") LocalDateTime deadline,
        Integer orderNum) {
}
