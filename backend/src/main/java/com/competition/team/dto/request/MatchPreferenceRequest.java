package com.competition.team.dto.request;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** 学生填报双向志愿(数组顺序即志愿优先级) */
public record MatchPreferenceRequest(
        @NotEmpty(message = "请至少选择一个志愿岗位") List<Long> recruitmentIds) {
}
