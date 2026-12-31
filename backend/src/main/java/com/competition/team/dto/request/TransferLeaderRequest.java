package com.competition.team.dto.request;

import jakarta.validation.constraints.NotNull;

/** 发起队长转让 */
public record TransferLeaderRequest(
        @NotNull(message = "请选择接任成员") Long targetUserId) {
}
