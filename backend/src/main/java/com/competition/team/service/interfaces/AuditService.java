package com.competition.team.service.interfaces;

import com.competition.team.common.PageResult;
import com.competition.team.dto.request.CreateReportRequest;
import com.competition.team.dto.request.HandleReportRequest;
import com.competition.team.dto.response.AdminOverview;
import com.competition.team.dto.response.ReportView;
import com.competition.team.entity.enums.ReportStatus;

import java.util.List;

/**
 * 内容举报与审核服务
 */
public interface AuditService {

    /** 提交举报 */
    ReportView report(Long reporterId, CreateReportRequest request);

    /** 举报分页(管理员) */
    PageResult<ReportView> page(ReportStatus status, String targetType, Integer pageNum, Integer pageSize);

    /** 我提交的举报 */
    List<ReportView> myReports(Long reporterId);

    /** 审核处理(管理员) */
    ReportView handle(Long auditorId, Long reportId, HandleReportRequest request);

    /** 管理后台概览 */
    AdminOverview overview();
}
