package com.competition.team.dto.response;

import java.time.LocalDateTime;

/** 后台操作审计日志视图 */
public record OperationLogView(
        Long id,
        Long operatorId,
        String operatorName,
        String action,
        String targetType,
        Long targetId,
        String detail,
        LocalDateTime createTime) {
}
