package com.competition.team.dto.request;

import jakarta.validation.constraints.*;

/** 创建团队请求 */
public record CreateTeamRequest(
        @NotBlank(message = "团队名称不能为空") @Size(max = 100) String name,
        @NotBlank(message = "团队类型不能为空") @Pattern(regexp = "COMPETITION|CUSTOM", message = "团队类型须为 COMPETITION 或 CUSTOM") String type,
        Long competitionId,
        @NotNull(message = "最大人数不能为空") @Min(value = 2, message = "团队至少2人") @Max(value = 50) Integer maxSize,
        String description) {
}
