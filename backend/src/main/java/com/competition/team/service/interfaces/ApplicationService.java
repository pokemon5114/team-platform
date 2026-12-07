package com.competition.team.service.interfaces;

import com.competition.team.common.PageResult;
import com.competition.team.dto.request.ApplicationRequest;
import com.competition.team.dto.request.ReviewRequest;
import com.competition.team.dto.response.ApplicationView;
import org.springframework.core.io.Resource;

/**
 * 申请服务
 */
public interface ApplicationService {

    ApplicationView submit(Long userId, ApplicationRequest request);

    PageResult<ApplicationView> myApplications(Long userId, Integer pageNum, Integer pageSize);

    long myPendingCount(Long userId);

    void cancel(Long userId, Long applicationId);

    PageResult<ApplicationView> teamApplications(Long userId, Long teamId, Integer pageNum, Integer pageSize);

    ApplicationView review(Long userId, Long applicationId, ReviewRequest request);

    /** 队长下载申请佐证附件 */
    Evidence downloadEvidence(Long userId, Long applicationId);

    record Evidence(Resource resource, String fileName) {
    }
}
