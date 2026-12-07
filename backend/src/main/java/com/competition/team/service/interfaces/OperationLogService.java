package com.competition.team.service.interfaces;

import com.competition.team.common.PageResult;
import com.competition.team.dto.response.OperationLogView;

/** 后台敏感操作审计日志 */
public interface OperationLogService {

    /** 记录一条审计日志;失败不影响主业务 */
    void record(Long operatorId, String action, String targetType, Long targetId, String detail);

    PageResult<OperationLogView> page(String keyword, String action, String targetType,
                                      Integer pageNum, Integer pageSize);
}
