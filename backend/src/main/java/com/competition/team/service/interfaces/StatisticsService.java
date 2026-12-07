package com.competition.team.service.interfaces;

import com.competition.team.dto.response.PlatformReportView;
import com.competition.team.dto.response.PlatformStatistics;

import java.util.List;

/**
 * 平台统计报表服务
 */
public interface StatisticsService {

    /** 生成实时统计(不落库) */
    PlatformStatistics generate(String dimension, String period);

    /** 生成并保存快照 */
    PlatformReportView snapshot(Long creatorId, String dimension, String period);

    /** 最近快照列表 */
    List<PlatformReportView> history(Integer limit);

    /** 删除快照 */
    void deleteSnapshot(Long id);
}
