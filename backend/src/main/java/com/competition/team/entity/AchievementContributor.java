package com.competition.team.entity;

import lombok.Data;

/** 成果贡献人 */
@Data
public class AchievementContributor {
    private Long id;
    private Long achievementId;
    private Long userId;
    /** 贡献说明,如:方案设计 / 前端开发 / 数据分析 */
    private String contribution;
}
