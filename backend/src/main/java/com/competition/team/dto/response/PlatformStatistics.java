package com.competition.team.dto.response;

import lombok.Data;

import java.util.List;

/** 平台统计报表数据 */
@Data
public class PlatformStatistics {
    private String dimension;
    private String period;
    private String generatedAt;
    private long totalUsers;
    private long totalStudents;
    private long totalTeachers;
    private long totalTeams;
    private long totalProjects;
    private long totalAchievements;
    private long pendingAchievements;
    private long publishedCompetitions;
    private List<MetricItem> collegeDistribution;
    private List<MetricItem> hotTags;
    private List<MetricItem> competitionDistribution;
    private List<MetricItem> teamStatusDistribution;
}
