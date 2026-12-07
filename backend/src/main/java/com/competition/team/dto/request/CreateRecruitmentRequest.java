package com.competition.team.dto.request;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

/** 发布招募请求 */
public record CreateRecruitmentRequest(
        @NotNull(message = "团队ID不能为空") Long teamId,
        Long competitionId,
        @NotBlank(message = "岗位名称不能为空") @Size(max = 50) String positionName,
        List<String> skillRequirements,
        String jobDescription,
        @Min(value = 1, message = "需求人数至少为1") Integer neededNumber,
        String assessmentMode,
        LocalDateTime deadline) {
}
