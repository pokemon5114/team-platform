package com.competition.team.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** 竞赛信息维护请求(管理员) */
public record CompetitionRequest(
        @NotBlank(message = "竞赛名称不能为空") @Size(max = 200) String name,
        @Size(max = 30) String season,
        @Size(max = 2000) String description,
        @Size(max = 50) String category,
        LocalDateTime signUpStart,
        LocalDateTime signUpEnd,
        @Min(1) @Max(100) Integer maxTeamSize) {
}
