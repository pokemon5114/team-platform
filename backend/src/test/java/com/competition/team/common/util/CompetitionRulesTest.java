package com.competition.team.common.util;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.entity.Competition;
import com.competition.team.entity.enums.CompetitionStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 竞赛报名规则纯单元测试,不依赖 Spring 容器与数据库 */
class CompetitionRulesTest {

    private Competition competition(CompetitionStatus status, LocalDateTime start, LocalDateTime end) {
        Competition competition = new Competition();
        competition.setName("测试竞赛");
        competition.setStatus(status);
        competition.setSignUpStart(start);
        competition.setSignUpEnd(end);
        return competition;
    }

    @Test
    void 已下架竞赛禁止参与() {
        Competition offline = competition(CompetitionStatus.OFFLINE, null, null);
        assertThrows(BusinessException.class, () -> CompetitionRules.requirePublished(offline));
    }

    @Test
    void 报名未开始禁止创建团队() {
        Competition future = competition(CompetitionStatus.PUBLISHED,
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(10));
        assertThrows(BusinessException.class, () -> CompetitionRules.requireSignUpOpen(future));
    }

    @Test
    void 报名已截止禁止创建团队() {
        Competition expired = competition(CompetitionStatus.PUBLISHED,
                LocalDateTime.now().minusDays(10), LocalDateTime.now().minusDays(1));
        assertThrows(BusinessException.class, () -> CompetitionRules.requireSignUpOpen(expired));
    }

    @Test
    void 报名期内且已上架允许参与() {
        Competition open = competition(CompetitionStatus.PUBLISHED,
                LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));
        assertDoesNotThrow(() -> CompetitionRules.requireOpenForRegistration(open));
    }

    @Test
    void 未配置报名时间视为不限制() {
        Competition noWindow = competition(CompetitionStatus.PUBLISHED, null, null);
        assertDoesNotThrow(() -> CompetitionRules.requireOpenForRegistration(noWindow));
    }
}
