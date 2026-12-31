package com.competition.team.dto.response;

import lombok.Data;

/** 成果贡献人视图 */
@Data
public class AchievementContributorView {
    private Long id;
    private Long achievementId;
    private Long userId;
    private String userName;
    private String contribution;
}
