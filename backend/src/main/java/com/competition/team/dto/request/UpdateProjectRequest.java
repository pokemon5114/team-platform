package com.competition.team.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** 更新项目请求(字段可选) */
public record UpdateProjectRequest(
        @Size(max = 200) String name,
        String description,
        LocalDate startDate,
        LocalDate endDate,
        @Pattern(regexp = "PLANNING|IN_PROGRESS|COMPLETED", message = "项目状态不合法") String status,
        Long teamId) {
}
