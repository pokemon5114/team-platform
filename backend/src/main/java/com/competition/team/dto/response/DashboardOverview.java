package com.competition.team.dto.response;

/** 数据看板顶部核心指标 */
public record DashboardOverview(long userCount,
                                long studentCount,
                                long teacherCount,
                                long teamCount,
                                long projectCount,
                                long applicationCount,
                                long achievementCount,
                                long competitionCount,
                                long taskTotal,
                                long taskDone) {
}
