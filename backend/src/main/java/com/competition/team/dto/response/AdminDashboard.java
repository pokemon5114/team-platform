package com.competition.team.dto.response;

import java.util.List;

/** 管理后台数据看板 */
public record AdminDashboard(DashboardOverview overview,
                             List<DashboardPoint> applicationTrend,
                             List<DashboardPoint> teamStatus,
                             List<DashboardPoint> projectStatus,
                             List<DashboardPoint> achievementCategory,
                             List<DashboardPoint> achievementStatus,
                             List<DashboardPoint> taskStatus,
                             List<DashboardPoint> competitionTeams,
                             List<TeacherWorkloadRow> teacherWorkload) {
}
