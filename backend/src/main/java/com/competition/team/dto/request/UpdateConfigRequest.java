package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;

/** 更新规则配置 */
public record UpdateConfigRequest(@NotBlank(message = "配置值不能为空") String value) {
}
