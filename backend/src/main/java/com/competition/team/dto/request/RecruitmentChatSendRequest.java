package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 候选人沟通发送消息请求 */
public record RecruitmentChatSendRequest(
        @NotBlank(message = "消息内容不能为空") @Size(max = 1000, message = "消息内容不能超过1000字") String content) {
}
