package com.competition.team.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 更新团队请求(字段可选) */
public record UpdateTeamRequest(
        @Size(max = 100) String name,
        @Min(2) @Max(50) Integer maxSize,
        @Pattern(regexp = "RECRUITING|FULL|CLOSED", message = "团队状态不合法") String status,
        String description) {
}
