package com.competition.team.common.util;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.entity.Competition;
import com.competition.team.entity.enums.CompetitionStatus;

import java.time.LocalDateTime;

/**
 * 竞赛业务规则校验:
 * BR-14 已下架竞赛不可创建团队、发布招募或关联项目
 * BR-15 竞赛报名期外不可创建竞赛团队
 */
public final class CompetitionRules {

    private CompetitionRules() {
    }

    /** 已下架竞赛禁止参与 */
    public static void requirePublished(Competition competition) {
        if (competition.getStatus() == CompetitionStatus.OFFLINE) {
            throw BusinessException.of(ErrorCode.CONFLICT, "竞赛「" + competition.getName() + "」已下架,无法参与");
        }
    }

    /** 校验报名时间窗口 */
    public static void requireSignUpOpen(Competition competition) {
        LocalDateTime now = LocalDateTime.now();
        if (competition.getSignUpStart() != null && now.isBefore(competition.getSignUpStart())) {
            throw BusinessException.of(ErrorCode.CONFLICT, "竞赛「" + competition.getName() + "」报名尚未开始");
        }
        if (competition.getSignUpEnd() != null && now.isAfter(competition.getSignUpEnd())) {
            throw BusinessException.of(ErrorCode.CONFLICT, "竞赛「" + competition.getName() + "」报名已截止");
        }
    }

    /** 上架且报名开放 */
    public static void requireOpenForRegistration(Competition competition) {
        requirePublished(competition);
        requireSignUpOpen(competition);
    }
}
