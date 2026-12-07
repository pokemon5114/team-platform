package com.competition.team.dto.request;

import jakarta.validation.constraints.NotNull;

/** 团队绑定指导教师请求 */
public record BindTeacherRequest(
        @NotNull(message = "教师ID不能为空") Long teacherId) {
}
