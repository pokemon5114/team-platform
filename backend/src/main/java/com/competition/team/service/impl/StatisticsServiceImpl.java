package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.JsonUtils;
import com.competition.team.dto.response.PlatformReportView;
import com.competition.team.dto.response.PlatformStatistics;
import com.competition.team.entity.PlatformReport;
import com.competition.team.entity.enums.ReportDimension;
import com.competition.team.entity.enums.ReportPeriod;
import com.competition.team.repository.PlatformReportRepository;
import com.competition.team.repository.StatisticsRepository;
import com.competition.team.service.interfaces.StatisticsService;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StatisticsServiceImpl implements StatisticsService {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final StatisticsRepository statisticsRepository;
    private final PlatformReportRepository platformReportRepository;

    @Override
    public PlatformStatistics generate(String dimension, String period) {
        ReportDimension dim = parseDimension(dimension);
        ReportPeriod p = parsePeriod(period);
        LocalDateTime since = since(p);
        PlatformStatistics stats = new PlatformStatistics();
        stats.setDimension(dim.name());
        stats.setPeriod(p.name());
        stats.setGeneratedAt(LocalDateTime.now().format(FORMATTER));
        stats.setTotalUsers(statisticsRepository.countUsers(since));
        stats.setTotalStudents(statisticsRepository.countUsersByRole("STUDENT", since));
        stats.setTotalTeachers(statisticsRepository.countUsersByRole("TEACHER", since));
        stats.setTotalTeams(statisticsRepository.countTeams(since));
        stats.setTotalProjects(statisticsRepository.countProjects(since));
        stats.setTotalAchievements(statisticsRepository.countAchievements(since));
        stats.setPendingAchievements(statisticsRepository.countPendingAchievements(since));
        stats.setPublishedCompetitions(statisticsRepository.countPublishedCompetitions());
        stats.setCollegeDistribution(statisticsRepository.countByCollege(since));
        stats.setHotTags(statisticsRepository.topTags(since));
        stats.setCompetitionDistribution(statisticsRepository.teamsByCompetition(since));
        stats.setTeamStatusDistribution(statisticsRepository.teamsByStatus(since));
        return stats;
    }

    @Override
    public PlatformReportView snapshot(Long creatorId, String dimension, String period) {
        PlatformStatistics stats = generate(dimension, period);
        PlatformReport report = new PlatformReport();
        report.setDimension(stats.getDimension());
        report.setPeriod(stats.getPeriod());
        report.setContent(JsonUtils.write(stats));
        report.setCreatorId(creatorId);
        platformReportRepository.insert(report);
        return toView(platformReportRepository.findById(report.getId()));
    }

    @Override
    public List<PlatformReportView> history(Integer limit) {
        int size = limit == null || limit <= 0 ? 20 : Math.min(limit, 100);
        return platformReportRepository.findLatest(size).stream().map(this::toView).toList();
    }

    @Override
    public void deleteSnapshot(Long id) {
        if (platformReportRepository.findById(id) == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "报表快照不存在");
        }
        platformReportRepository.deleteById(id);
    }

    private PlatformReportView toView(PlatformReport report) {
        PlatformStatistics stats = JsonUtils.read(report.getContent(), new TypeReference<>() {
        });
        return new PlatformReportView(report.getId(), report.getDimension(), report.getPeriod(),
                stats, report.getCreatorId(), report.getCreateTime());
    }

    private LocalDateTime since(ReportPeriod period) {
        LocalDateTime now = LocalDateTime.now();
        return switch (period) {
            case WEEK -> now.minusDays(7);
            case MONTH -> now.minusMonths(1);
            case ALL -> LocalDateTime.of(2000, 1, 1, 0, 0);
        };
    }

    private ReportDimension parseDimension(String dimension) {
        if (dimension == null || dimension.isBlank()) {
            return ReportDimension.OVERVIEW;
        }
        try {
            return ReportDimension.valueOf(dimension.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "统计维度不合法");
        }
    }

    private ReportPeriod parsePeriod(String period) {
        if (period == null || period.isBlank()) {
            return ReportPeriod.ALL;
        }
        try {
            return ReportPeriod.valueOf(period.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "统计周期不合法");
        }
    }
}
