package com.competition.team.dto.request;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

/** 创建项目请求 */
public record CreateProjectRequest(
        @NotBlank(message = "项目名称不能为空") @Size(max = 200) String name,
        @NotBlank(message = "项目类型不能为空") @Pattern(regexp = "COMPETITION|CUSTOM", message = "项目类型须为 COMPETITION 或 CUSTOM") String type,
        Long competitionId,
        String description,
        LocalDate startDate,
        LocalDate endDate,
        Long teamId) {
}
