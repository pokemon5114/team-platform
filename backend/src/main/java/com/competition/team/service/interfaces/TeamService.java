package com.competition.team.service.interfaces;

import com.competition.team.common.PageResult;
import com.competition.team.dto.request.CreateTeamRequest;
import com.competition.team.dto.request.UpdateTeamRequest;
import com.competition.team.dto.response.LeadershipTransferView;
import com.competition.team.dto.response.MemberView;
import com.competition.team.dto.response.TeamDetailResponse;
import com.competition.team.dto.response.TeamView;
import com.competition.team.entity.enums.TeamStatus;

import java.util.List;

/**
 * 团队服务
 */
public interface TeamService {

    TeamView create(Long userId, CreateTeamRequest request);

    PageResult<TeamView> page(String keyword, TeamStatus status, String type,
                              Long competitionId, String category,
                              Integer pageNum, Integer pageSize);

    TeamDetailResponse detail(Long teamId);

    TeamView update(Long userId, Long teamId, UpdateTeamRequest request);

    void dissolve(Long userId, Long teamId);

    List<MemberView> members(Long teamId);

    void removeMember(Long userId, Long teamId, Long memberId);

    /** 负责人设置或取消副队长 */
    void updateMemberRole(Long operatorId, Long teamId, Long memberId, String role);

    /** 负责人发起队长转让,需接任成员确认后生效 */
    LeadershipTransferView requestLeaderTransfer(Long operatorId, Long teamId, Long targetUserId);

    /** 当前用户在该团队待确认的队长转让请求(发起人或接任人) */
    LeadershipTransferView pendingLeaderTransfer(Long teamId, Long userId);

    /** 接任成员回应队长转让 */
    LeadershipTransferView respondLeaderTransfer(Long userId, Long transferId, boolean accept);

    /** 发起人取消队长转让 */
    void cancelLeaderTransfer(Long userId, Long transferId);

    /** 成员主动退出团队 */
    void leaveTeam(Long userId, Long teamId);

    List<TeamView> myCreated(Long userId);

    List<TeamView> myJoined(Long userId);

    /** 负责人绑定指导教师 */
    TeamView bindTeacher(Long userId, Long teamId, Long teacherId);

    /** 负责人解绑指导教师 */
    TeamView unbindTeacher(Long userId, Long teamId);

    /** 教师指导的团队 */
    List<TeamView> myGuided(Long teacherId);

    /** 供申请/邀请流程调用:校验后将用户加入团队并维护人数与状态 */
    void addMember(Long teamId, Long userId);

    /** 竞赛报名截止后,自动关闭该竞赛下仍在招募的团队及其开放岗位 */
    int closeExpiredCompetitionTeams();
}
