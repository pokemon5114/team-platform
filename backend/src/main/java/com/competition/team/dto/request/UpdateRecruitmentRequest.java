package com.competition.team.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/** 更新招募请求(字段可选) */
public record UpdateRecruitmentRequest(
        @Size(max = 50) String positionName,
        List<String> skillRequirements,
        String jobDescription,
        @Min(1) Integer neededNumber,
        String assessmentMode,
        LocalDateTime deadline) {
}
