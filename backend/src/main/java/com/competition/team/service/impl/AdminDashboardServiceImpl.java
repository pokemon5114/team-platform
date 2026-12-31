package com.competition.team.service.impl;

import com.competition.team.dto.response.AdminDashboard;
import com.competition.team.dto.response.DashboardOverview;
import com.competition.team.dto.response.DashboardPoint;
import com.competition.team.repository.AdminDashboardRepository;
import com.competition.team.service.interfaces.AdminDashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 数据看板:聚合平台核心指标、近 14 天趋势与分布数据 */
@Service
@RequiredArgsConstructor
public class AdminDashboardServiceImpl implements AdminDashboardService {

    private static final DateTimeFormatter KEY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter LABEL_FORMAT = DateTimeFormatter.ofPattern("MM-dd");

    private final AdminDashboardRepository repository;

    @Override
    public AdminDashboard load() {
        Map<String, Long> trendMap = new HashMap<>();
        LocalDate today = LocalDate.now();
        // 起始日期由 SQL 参数传入,保持查询语句在 MySQL 与 H2 下都可执行
        for (DashboardPoint point : repository.applicationTrend(today.minusDays(29))) {
            trendMap.put(point.getLabel(), point.getValue());
        }
        List<DashboardPoint> trend = new ArrayList<>();
        for (int i = 29; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            trend.add(new DashboardPoint(date.format(LABEL_FORMAT),
                    trendMap.getOrDefault(date.format(KEY_FORMAT), 0L)));
        }
        DashboardOverview overview = new DashboardOverview(
                repository.countUsers(),
                repository.countStudents(),
                repository.countTeachers(),
                repository.countTeams(),
                repository.countProjects(),
                repository.countApplications(),
                repository.countAchievements(),
                repository.countCompetitions(),
                repository.countTasks(),
                repository.countDoneTasks());
        return new AdminDashboard(overview, trend,
                repository.teamStatus(),
                repository.projectStatus(),
                repository.achievementCategory(),
                repository.achievementStatus(),
                repository.taskStatus(),
                repository.competitionTeams(),
                repository.teacherWorkload());
    }
}
