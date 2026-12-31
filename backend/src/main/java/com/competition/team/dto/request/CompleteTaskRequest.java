package com.competition.team.dto.request;

import jakarta.validation.constraints.Size;

/** 完成任务请求(可填写成果说明) */
public record CompleteTaskRequest(
        @Size(max = 2000) String outcome) {
}
