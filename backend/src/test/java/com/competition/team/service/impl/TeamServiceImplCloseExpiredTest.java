package com.competition.team.service.impl;

import com.competition.team.entity.Application;
import com.competition.team.entity.Competition;
import com.competition.team.entity.Team;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.entity.enums.TeamStatus;
import com.competition.team.repository.ApplicationRepository;
import com.competition.team.repository.CompetitionRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.TeamMemberRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamServiceImplCloseExpiredTest {

    @Mock
    private TeamRepository teamRepository;
    @Mock
    private TeamMemberRepository teamMemberRepository;
    @Mock
    private RecruitmentRepository recruitmentRepository;
    @Mock
    private CompetitionRepository competitionRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ApplicationRepository applicationRepository;
    @Mock
    private WaitlistPromoter waitlistPromoter;

    @InjectMocks
    private TeamServiceImpl teamService;

    private Competition competition() {
        Competition competition = new Competition();
        competition.setId(1L);
        competition.setName("测试竞赛");
        return competition;
    }

    private Team team(Long id, TeamStatus status) {
        Team team = new Team();
        team.setId(id);
        team.setName("团队" + id);
        team.setStatus(status);
        return team;
    }

    @Test
    void 竞赛截止后关闭招募中团队并失效申请() {
        Competition competition = competition();
        Team team = team(10L, TeamStatus.RECRUITING);
        Application application = new Application();
        application.setId(100L);
        application.setUserId(9L);

        when(competitionRepository.findExpired()).thenReturn(List.of(competition));
        when(teamRepository.findTeamsToClose(1L)).thenReturn(List.of(team));
        when(recruitmentRepository.closeOpenByTeamId(10L)).thenReturn(0);
        when(applicationRepository.findActiveByTeam(10L)).thenReturn(List.of(application));

        assertEquals(1, teamService.closeExpiredCompetitionTeams());

        verify(teamRepository).updateStatus(10L, TeamStatus.CLOSED);
        verify(applicationRepository).rejectActiveByTeam(eq(10L), anyString());
        verify(notificationService).send(9L, NotificationType.APPLICATION, "申请已自动失效",
                "「测试竞赛」报名已截止,「团队10」停止招募,你的入队申请已自动失效");
    }

    @Test
    void 团队已关闭但仍有开放岗位时继续收尾() {
        Competition competition = competition();
        Team team = team(11L, TeamStatus.CLOSED);

        when(competitionRepository.findExpired()).thenReturn(List.of(competition));
        when(teamRepository.findTeamsToClose(1L)).thenReturn(List.of(team));
        when(recruitmentRepository.closeOpenByTeamId(11L)).thenReturn(2);
        when(applicationRepository.findActiveByTeam(11L)).thenReturn(List.of());

        assertEquals(1, teamService.closeExpiredCompetitionTeams());

        verify(teamRepository, never()).updateStatus(anyLong(), any());
        verify(applicationRepository, never()).rejectActiveByTeam(anyLong(), anyString());
    }

    @Test
    void 没有截止竞赛时不产生任何变更() {
        when(competitionRepository.findExpired()).thenReturn(List.of());

        assertEquals(0, teamService.closeExpiredCompetitionTeams());

        verify(teamRepository, never()).updateStatus(anyLong(), any());
        verify(notificationService, never()).send(anyLong(), any(), anyString(), anyString());
    }

    @Test
    void 多个团队全部需要关闭时逐个通知申请人() {
        Competition competition = competition();
        Team first = team(21L, TeamStatus.RECRUITING);
        Team second = team(22L, TeamStatus.RECRUITING);
        Application application = new Application();
        application.setId(200L);
        application.setUserId(8L);

        when(competitionRepository.findExpired()).thenReturn(List.of(competition));
        when(teamRepository.findTeamsToClose(1L)).thenReturn(List.of(first, second));
        when(recruitmentRepository.closeOpenByTeamId(21L)).thenReturn(0);
        when(recruitmentRepository.closeOpenByTeamId(22L)).thenReturn(0);
        when(applicationRepository.findActiveByTeam(21L)).thenReturn(List.of());
        when(applicationRepository.findActiveByTeam(22L)).thenReturn(List.of(application));

        assertEquals(2, teamService.closeExpiredCompetitionTeams());

        verify(teamRepository, times(2)).updateStatus(anyLong(), eq(TeamStatus.CLOSED));
        verify(notificationService, times(1)).send(eq(8L), eq(NotificationType.APPLICATION), anyString(), anyString());
    }
}
