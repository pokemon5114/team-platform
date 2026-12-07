package com.competition.team.dto.response;

import java.time.LocalDateTime;

/** 队长转让请求视图 */
public record LeadershipTransferView(
        Long id,
        Long teamId,
        String teamName,
        Long fromUserId,
        String fromUserName,
        Long toUserId,
        String toUserName,
        String status,
        LocalDateTime createTime) {
}
