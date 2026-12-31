package com.competition.team.dto.request;

import jakarta.validation.constraints.NotNull;

/** 接任成员回应队长转让 */
public record RespondTransferRequest(
        @NotNull(message = "请选择接受或拒绝") Boolean accept) {
}
