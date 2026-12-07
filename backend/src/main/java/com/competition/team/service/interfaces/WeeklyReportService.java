package com.competition.team.service.interfaces;

import com.competition.team.dto.request.ReviewWeeklyReportRequest;
import com.competition.team.dto.request.SubmitWeeklyReportRequest;
import com.competition.team.dto.request.SummaryWeeklyReportRequest;
import com.competition.team.dto.response.WeeklyReportView;

import java.time.LocalDate;
import java.util.List;

/** 项目周报服务(成员提交 → 队长汇总 → 教师批阅) */
public interface WeeklyReportService {

    /** 项目周报列表;weekStart 为空时返回全部周次 */
    List<WeeklyReportView> list(Long projectId, LocalDate weekStart);

    /** 成员提交(或修改)本人本周周报 */
    WeeklyReportView submit(Long userId, Long projectId, SubmitWeeklyReportRequest request);

    /** 队长汇总本周成员周报 */
    WeeklyReportView summary(Long userId, Long projectId, SummaryWeeklyReportRequest request);

    /** 指导教师批阅队长汇总 */
    WeeklyReportView review(Long userId, Long projectId, Long reportId, ReviewWeeklyReportRequest request);
}
