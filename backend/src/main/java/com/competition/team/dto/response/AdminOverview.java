package com.competition.team.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 管理后台概览 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminOverview {
    /** 用户总数 */
    private long userCount;
    /** 学生数 */
    private long studentCount;
    /** 教师数 */
    private long teacherCount;
    /** 团队数 */
    private long teamCount;
    /** 招募中团队数 */
    private long recruitingTeamCount;
    /** 项目数 */
    private long projectCount;
    /** 开放招募岗位数 */
    private long openRecruitmentCount;
    /** 成果数 */
    private long achievementCount;
    /** 待处理举报数 */
    private long pendingReportCount;
    /** 教师反馈数 */
    private long feedbackCount;
}
