package com.competition.team.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 批量发送入队邀请(用于反向推荐 Top-K 候选人一键邀请、稳定匹配结果一键邀请) */
public record BatchInvitationRequest(
        @NotNull(message = "团队ID不能为空") Long teamId,
        Long recruitmentId,
        @NotEmpty(message = "请选择要邀请的候选人") List<Long> userIds,
        @Size(max = 500, message = "邀请消息不能超过500字") String message) {
}
