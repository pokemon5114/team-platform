package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 技能标签库维护请求(管理员) */
public record SkillTagManageRequest(
        @NotBlank(message = "标签名不能为空") @Size(max = 50) String tagName,
        @Size(max = 50) String category,
        @Size(max = 255) String description) {
}
