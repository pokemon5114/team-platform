package com.competition.team.service.impl;

import com.competition.team.common.PageResult;
import com.competition.team.common.util.PageUtils;
import com.competition.team.dto.response.OperationLogView;
import com.competition.team.entity.OperationLog;
import com.competition.team.entity.User;
import com.competition.team.repository.OperationLogRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.OperationLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OperationLogServiceImpl implements OperationLogService {

    private final OperationLogRepository operationLogRepository;
    private final UserRepository userRepository;

    @Override
    public void record(Long operatorId, String action, String targetType, Long targetId, String detail) {
        if (operatorId == null || action == null) {
            return;
        }
        try {
            User operator = userRepository.findById(operatorId);
            OperationLog log = new OperationLog();
            log.setOperatorId(operatorId);
            log.setOperatorName(operator == null ? null : operator.getRealName());
            log.setAction(action);
            log.setTargetType(targetType);
            log.setTargetId(targetId);
            log.setDetail(detail);
            operationLogRepository.insert(log);
        } catch (Exception e) {
            // 审计日志失败不应影响主业务流程
            log.warn("记录操作日志失败: action={}, target={}#{}", action, targetType, targetId, e);
        }
    }

    @Override
    public PageResult<OperationLogView> page(String keyword, String action, String targetType,
                                             Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        long total = operationLogRepository.count(keyword, action, targetType);
        List<OperationLogView> list = operationLogRepository
                .page(keyword, action, targetType, PageUtils.offset(num, size), size)
                .stream()
                .map(this::toView)
                .toList();
        return PageResult.of(total, num, size, list);
    }

    private OperationLogView toView(OperationLog log) {
        return new OperationLogView(log.getId(), log.getOperatorId(), log.getOperatorName(),
                log.getAction(), log.getTargetType(), log.getTargetId(), log.getDetail(), log.getCreateTime());
    }
}
