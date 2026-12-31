package com.competition.team.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** 更新里程碑请求(字段可选) */
public record UpdateMilestoneRequest(
        @Size(max = 100) String name,
        String description,
        LocalDateTime deadline,
        @Pattern(regexp = "PENDING|IN_PROGRESS|COMPLETED", message = "里程碑状态不合法") String status,
        Integer orderNum) {
}
