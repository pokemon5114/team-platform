package com.competition.team.service.impl;

import com.competition.team.common.PageResult;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.CompetitionRules;
import com.competition.team.common.util.PageUtils;
import com.competition.team.dto.request.CreateTeamRequest;
import com.competition.team.dto.request.UpdateTeamRequest;
import com.competition.team.dto.response.LeadershipTransferView;
import com.competition.team.dto.response.MemberView;
import com.competition.team.dto.response.RecruitmentResponse;
import com.competition.team.dto.response.TeamDetailResponse;
import com.competition.team.dto.response.TeamView;
import com.competition.team.entity.Competition;
import com.competition.team.entity.LeadershipTransfer;
import com.competition.team.entity.Team;
import com.competition.team.entity.TeamMember;
import com.competition.team.entity.User;
import com.competition.team.entity.Application;
import com.competition.team.entity.enums.ApplicationStatus;
import com.competition.team.entity.enums.MemberRole;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.entity.enums.TeamStatus;
import com.competition.team.entity.enums.TeamType;
import com.competition.team.entity.enums.TransferStatus;
import com.competition.team.entity.enums.UserRole;
import com.competition.team.repository.CompetitionRepository;
import com.competition.team.repository.ApplicationRepository;
import com.competition.team.repository.LeadershipTransferRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.TeamMemberRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.NotificationService;
import com.competition.team.service.interfaces.OperationLogService;
import com.competition.team.service.interfaces.SystemConfigService;
import com.competition.team.service.interfaces.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TeamServiceImpl implements TeamService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final RecruitmentRepository recruitmentRepository;
    private final CompetitionRepository competitionRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final ApplicationRepository applicationRepository;
    private final WaitlistPromoter waitlistPromoter;
    private final SystemConfigService systemConfigService;
    private final LeadershipTransferRepository leadershipTransferRepository;
    private final OperationLogService operationLogService;

    @Override
    @Transactional
    public TeamView create(Long userId, CreateTeamRequest request) {
        User creator = userRepository.findById(userId);
        if (creator == null
                || (creator.getRole() != UserRole.STUDENT && creator.getRole() != UserRole.LEADER)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅学生可创建团队,教师请通过团队邀请担任指导教师");
        }
        TeamType type;
        try {
            type = TeamType.valueOf(request.type());
        } catch (IllegalArgumentException e) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "团队类型不合法");
        }
        if (type == TeamType.COMPETITION) {
            if (request.competitionId() == null) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "竞赛类团队必须关联竞赛");
            }
            Competition competition = competitionRepository.findById(request.competitionId());
            if (competition == null) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "关联竞赛不存在");
            }
            CompetitionRules.requireOpenForRegistration(competition);
            if (competition.getMaxTeamSize() != null && request.maxSize() > competition.getMaxTeamSize()) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR,
                        "团队人数不能超过竞赛限制(" + competition.getMaxTeamSize() + "人)");
            }
        }
        Team team = new Team();
        team.setName(request.name());
        team.setType(type);
        team.setLeaderId(userId);
        team.setCompetitionId(request.competitionId());
        team.setCurrentSize(1);
        team.setMaxSize(request.maxSize());
        team.setStatus(TeamStatus.RECRUITING);
        team.setDescription(request.description());
        teamRepository.insert(team);

        TeamMember leader = new TeamMember();
        leader.setTeamId(team.getId());
        leader.setUserId(userId);
        leader.setRole(MemberRole.LEADER);
        teamMemberRepository.insert(leader);

        // 普通学生创建团队后升级为负责人角色
        if (creator.getRole() == UserRole.STUDENT) {
            userRepository.updateRole(userId, UserRole.LEADER);
        }
        return teamRepository.findViewById(team.getId());
    }

    @Override
    public PageResult<TeamView> page(String keyword, TeamStatus status, String type,
                                     Long competitionId, String category,
                                     Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        long total = teamRepository.count(keyword, status, type, competitionId, category);
        List<TeamView> list = teamRepository.page(keyword, status, type, competitionId, category,
                PageUtils.offset(num, size), size);
        return PageResult.of(total, num, size, list);
    }

    @Override
    public TeamDetailResponse detail(Long teamId) {
        TeamView team = teamRepository.findViewById(teamId);
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        List<MemberView> members = teamMemberRepository.findByTeamId(teamId);
        List<RecruitmentResponse> recruitments = recruitmentRepository.findByTeamId(teamId).stream()
                .map(RecruitmentResponse::from)
                .toList();
        return new TeamDetailResponse(team, members, recruitments);
    }

    @Override
    public TeamView update(Long userId, Long teamId, UpdateTeamRequest request) {
        Team team = requireTeam(teamId);
        requireLeader(team, userId);
        if (StringUtils.hasText(request.name())) {
            team.setName(request.name());
        }
        if (request.maxSize() != null) {
            if (request.maxSize() < team.getCurrentSize()) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "最大人数不能小于当前人数");
            }
            team.setMaxSize(request.maxSize());
        }
        if (StringUtils.hasText(request.status())) {
            team.setStatus(TeamStatus.valueOf(request.status()));
        }
        if (request.description() != null) {
            team.setDescription(request.description());
        }
        teamRepository.update(team);
        return teamRepository.findViewById(teamId);
    }

    @Override
    @Transactional
    public void dissolve(Long userId, Long teamId) {
        Team team = requireTeam(teamId);
        requireLeader(team, userId);
        teamRepository.updateStatus(teamId, TeamStatus.CLOSED);
        recruitmentRepository.closeOpenByTeamId(teamId);
        for (MemberView member : teamMemberRepository.findByTeamId(teamId)) {
            if (!member.getUserId().equals(userId)) {
                notificationService.send(member.getUserId(), com.competition.team.entity.enums.NotificationType.TEAM,
                        "团队已解散", "团队「" + team.getName() + "」已被负责人解散");
            }
        }
        operationLogService.record(userId, "TEAM_DISSOLVE", "TEAM", teamId, "解散团队:" + team.getName());
    }

    @Override
    public List<MemberView> members(Long teamId) {
        requireTeam(teamId);
        return teamMemberRepository.findByTeamId(teamId);
    }

    @Override
    @Transactional
    public void removeMember(Long userId, Long teamId, Long memberId) {
        Team team = requireTeam(teamId);
        requireLeader(team, userId);
        TeamMember member = teamMemberRepository.findById(memberId);
        if (member == null || !member.getTeamId().equals(teamId)) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队成员不存在");
        }
        if (member.getUserId().equals(team.getLeaderId())) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "不能移除团队负责人");
        }
        teamMemberRepository.deleteById(memberId);
        teamRepository.adjustSize(teamId, -1);
        // 释放该成员占用的招募名额,使候补队列可以递补
        Application approved = applicationRepository.findApprovedByUserAndTeam(member.getUserId(), teamId);
        if (approved != null) {
            applicationRepository.updateStatus(approved.getId(), ApplicationStatus.LEFT.name());
        }
        // 满员团队移除成员后恢复招募
        Team latest = teamRepository.findById(teamId);
        if (latest.getStatus() == TeamStatus.FULL && latest.getCurrentSize() < latest.getMaxSize()) {
            teamRepository.updateStatus(teamId, TeamStatus.RECRUITING);
        }
        // P2:名额空出后自动从候补队列递补
        waitlistPromoter.promote(teamId);
        notificationService.send(member.getUserId(), com.competition.team.entity.enums.NotificationType.TEAM,
                "你已被移出团队", "你已被移出团队「" + team.getName() + "」");
        User removed = userRepository.findById(member.getUserId());
        operationLogService.record(userId, "TEAM_MEMBER_REMOVE", "TEAM", teamId,
                "移除成员:" + (removed == null ? "#" + member.getUserId() : removed.getRealName()));
    }

    @Override
    @Transactional
    public void updateMemberRole(Long operatorId, Long teamId, Long memberId, String role) {
        Team team = requireTeam(teamId);
        requireLeader(team, operatorId);
        MemberRole targetRole;
        try {
            targetRole = MemberRole.valueOf(role);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "成员角色不合法");
        }
        if (targetRole == MemberRole.LEADER) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "请使用「转让队长」功能变更负责人");
        }
        TeamMember member = teamMemberRepository.findById(memberId);
        if (member == null || !member.getTeamId().equals(teamId)) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队成员不存在");
        }
        if (member.getUserId().equals(team.getLeaderId())) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "不能修改负责人的角色");
        }
        teamMemberRepository.updateRole(teamId, member.getUserId(), targetRole);
        User target = userRepository.findById(member.getUserId());
        String name = target == null ? "#" + member.getUserId() : target.getRealName();
        String label = targetRole == MemberRole.VICE_LEADER ? "副队长" : "普通成员";
        notificationService.send(member.getUserId(), NotificationType.TEAM, "团队角色变更",
                "你在「" + team.getName() + "」中的角色已调整为" + label);
        operationLogService.record(operatorId,
                targetRole == MemberRole.VICE_LEADER ? "TEAM_ROLE_SET_VICE" : "TEAM_ROLE_SET_MEMBER",
                "TEAM", teamId, "将 " + name + " 设为" + label);
    }

    @Override
    @Transactional
    public LeadershipTransferView requestLeaderTransfer(Long operatorId, Long teamId, Long targetUserId) {
        Team team = requireTeam(teamId);
        requireLeader(team, operatorId);
        if (targetUserId == null || targetUserId.equals(operatorId)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "请选择其他成员接任队长");
        }
        TeamMember target = teamMemberRepository.findByTeamAndUser(teamId, targetUserId);
        if (target == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "对方不是本团队成员");
        }
        if (leadershipTransferRepository.findPendingByTeam(teamId) != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "已有待确认的队长转让请求,请等待对方处理或先取消");
        }
        LeadershipTransfer transfer = new LeadershipTransfer();
        transfer.setTeamId(teamId);
        transfer.setFromUserId(operatorId);
        transfer.setToUserId(targetUserId);
        transfer.setStatus(TransferStatus.PENDING);
        leadershipTransferRepository.insert(transfer);
        notificationService.send(targetUserId, NotificationType.TEAM, "队长转让请求",
                "「" + team.getName() + "」负责人请求将队长转让给你,请进入团队详情确认");
        operationLogService.record(operatorId, "TEAM_LEADER_TRANSFER_REQUEST", "TEAM", teamId,
                "发起队长转让给用户 #" + targetUserId);
        return toTransferView(transfer);
    }

    @Override
    public LeadershipTransferView pendingLeaderTransfer(Long teamId, Long userId) {
        LeadershipTransfer transfer = leadershipTransferRepository.findPendingForUser(teamId, userId);
        return transfer == null ? null : toTransferView(transfer);
    }

    @Override
    @Transactional
    public LeadershipTransferView respondLeaderTransfer(Long userId, Long transferId, boolean accept) {
        LeadershipTransfer transfer = leadershipTransferRepository.findById(transferId);
        if (transfer == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "转让请求不存在");
        }
        if (!transfer.getToUserId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "只有接任成员可以回应此转让请求");
        }
        if (transfer.getStatus() != TransferStatus.PENDING) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该转让请求已处理");
        }
        Team team = requireTeam(transfer.getTeamId());
        if (accept) {
            leadershipTransferRepository.updateStatus(transferId, TransferStatus.ACCEPTED);
            teamRepository.updateLeader(team.getId(), userId);
            teamMemberRepository.updateRole(team.getId(), transfer.getFromUserId(), MemberRole.MEMBER);
            teamMemberRepository.updateRole(team.getId(), userId, MemberRole.LEADER);
            notificationService.send(transfer.getFromUserId(), NotificationType.TEAM, "队长转让已确认",
                    "「" + team.getName() + "」负责人已变更为接任成员");
            notificationService.send(userId, NotificationType.TEAM, "你已成为团队负责人",
                    "你已成为「" + team.getName() + "」的负责人,可管理团队与审核申请");
            operationLogService.record(userId, "TEAM_LEADER_TRANSFER_ACCEPT", "TEAM", team.getId(),
                    "接受队长转让");
            transfer.setStatus(TransferStatus.ACCEPTED);
        } else {
            leadershipTransferRepository.updateStatus(transferId, TransferStatus.REJECTED);
            notificationService.send(transfer.getFromUserId(), NotificationType.TEAM, "队长转让被拒绝",
                    "接任成员暂时不接受成为「" + team.getName() + "」负责人");
            operationLogService.record(userId, "TEAM_LEADER_TRANSFER_REJECT", "TEAM", team.getId(),
                    "拒绝队长转让");
            transfer.setStatus(TransferStatus.REJECTED);
        }
        return toTransferView(transfer);
    }

    @Override
    @Transactional
    public void cancelLeaderTransfer(Long userId, Long transferId) {
        LeadershipTransfer transfer = leadershipTransferRepository.findById(transferId);
        if (transfer == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "转让请求不存在");
        }
        if (!transfer.getFromUserId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "只有发起人可以取消转让请求");
        }
        if (transfer.getStatus() != TransferStatus.PENDING) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该转让请求已处理");
        }
        leadershipTransferRepository.updateStatus(transferId, TransferStatus.CANCELLED);
        notificationService.send(transfer.getToUserId(), NotificationType.TEAM, "队长转让已取消",
                "对方已取消将队长转让给你的请求");
        operationLogService.record(userId, "TEAM_LEADER_TRANSFER_CANCEL", "TEAM",
                transfer.getTeamId(), "取消队长转让");
    }

    @Override
    @Transactional
    public void leaveTeam(Long userId, Long teamId) {
        Team team = requireTeam(teamId);
        TeamMember member = teamMemberRepository.findByTeamAndUser(teamId, userId);
        if (member == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "你不在该团队中");
        }
        if (team.getLeaderId().equals(userId)) {
            throw BusinessException.of(ErrorCode.CONFLICT, "负责人不能直接退出,请先转让队长或解散团队");
        }
        teamMemberRepository.deleteById(member.getId());
        teamRepository.adjustSize(teamId, -1);
        // 释放名额并允许候补递补
        Application approved = applicationRepository.findApprovedByUserAndTeam(userId, teamId);
        if (approved != null) {
            applicationRepository.updateStatus(approved.getId(), ApplicationStatus.LEFT.name());
        }
        Team latest = teamRepository.findById(teamId);
        if (latest.getStatus() == TeamStatus.FULL && latest.getCurrentSize() < latest.getMaxSize()) {
            teamRepository.updateStatus(teamId, TeamStatus.RECRUITING);
        }
        waitlistPromoter.promote(teamId);
        notificationService.send(team.getLeaderId(), NotificationType.TEAM, "成员退出团队",
                "成员已退出团队「" + team.getName() + "」");
        operationLogService.record(userId, "TEAM_MEMBER_LEAVE", "TEAM", teamId, "主动退出团队");
    }

    /** 组装转让请求视图(含团队与双方姓名) */
    private LeadershipTransferView toTransferView(LeadershipTransfer transfer) {
        Team team = teamRepository.findById(transfer.getTeamId());
        User from = userRepository.findById(transfer.getFromUserId());
        User to = userRepository.findById(transfer.getToUserId());
        return new LeadershipTransferView(transfer.getId(), transfer.getTeamId(),
                team == null ? null : team.getName(),
                transfer.getFromUserId(), from == null ? null : from.getRealName(),
                transfer.getToUserId(), to == null ? null : to.getRealName(),
                transfer.getStatus() == null ? null : transfer.getStatus().name(),
                transfer.getCreateTime());
    }

    @Override
    public List<TeamView> myCreated(Long userId) {
        return teamRepository.findByLeaderId(userId);
    }

    @Override
    public List<TeamView> myJoined(Long userId) {
        return teamRepository.findJoinedTeams(userId);
    }

    @Override
    @Transactional
    public TeamView bindTeacher(Long userId, Long teamId, Long teacherId) {
        Team team = requireTeam(teamId);
        requireLeader(team, userId);
        User teacher = userRepository.findById(teacherId);
        if (teacher == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "教师不存在");
        }
        if (teacher.getRole() != UserRole.TEACHER) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "该用户不是指导教师");
        }
        teamRepository.updateTeacher(teamId, teacherId);
        notificationService.send(teacherId, com.competition.team.entity.enums.NotificationType.TEAM,
                "收到团队指导邀请", "团队「" + team.getName() + "」已将你绑定为指导教师");
        return teamRepository.findViewById(teamId);
    }

    @Override
    public TeamView unbindTeacher(Long userId, Long teamId) {
        Team team = requireTeam(teamId);
        requireLeader(team, userId);
        teamRepository.clearTeacher(teamId);
        return teamRepository.findViewById(teamId);
    }

    @Override
    public List<TeamView> myGuided(Long teacherId) {
        return teamRepository.findByTeacherId(teacherId);
    }

    @Override
    @Transactional
    public void addMember(Long teamId, Long userId) {
        // 锁定团队行,串行化入队与人数变更,避免并发超招
        Team team = teamRepository.findByIdForUpdate(teamId);
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (team.getStatus() == TeamStatus.CLOSED) {
            throw BusinessException.of(ErrorCode.CONFLICT, "团队已关闭,无法加入");
        }
        if (team.getCurrentSize() >= team.getMaxSize()) {
            throw BusinessException.of(ErrorCode.CONFLICT, "团队人数已满");
        }
        if (teamMemberRepository.findByTeamAndUser(teamId, userId) != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该用户已是团队成员");
        }
        int maxActiveTeams = Math.max(1, systemConfigService.getInt("team.max.active"));
        if (teamMemberRepository.countActiveTeamsByUser(userId) >= maxActiveTeams) {
            throw BusinessException.of(ErrorCode.CONFLICT,
                    maxActiveTeams <= 1 ? "该用户已加入其他团队,无法加入"
                            : "该用户已达同时在队上限(" + maxActiveTeams + " 个),无法加入");
        }
        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        member.setRole(MemberRole.MEMBER);
        teamMemberRepository.insert(member);
        teamRepository.adjustSize(teamId, 1);

        Team latest = teamRepository.findById(teamId);
        if (latest.getCurrentSize() >= latest.getMaxSize()) {
            teamRepository.updateStatus(teamId, TeamStatus.FULL);
            recruitmentRepository.closeOpenByTeamId(teamId);
        }
    }

    @Override
    @Transactional
    public int closeExpiredCompetitionTeams() {
        int closedCount = 0;
        for (Competition competition : competitionRepository.findExpired()) {
            for (Team team : teamRepository.findTeamsToClose(competition.getId())) {
                boolean changed = false;
                if (team.getStatus() == TeamStatus.RECRUITING) {
                    teamRepository.updateStatus(team.getId(), TeamStatus.CLOSED);
                    changed = true;
                }
                int recruitmentsClosed = recruitmentRepository.closeOpenByTeamId(team.getId());
                if (changed || recruitmentsClosed > 0) {
                    closedCount++;
                    closePendingApplications(team, competition);
                }
            }
        }
        return closedCount;
    }

    /** 团队因竞赛截止关闭时,一并失效待处理申请并通知申请人 */
    private void closePendingApplications(Team team, Competition competition) {
        List<Application> actives = applicationRepository.findActiveByTeam(team.getId());
        if (actives.isEmpty()) {
            return;
        }
        applicationRepository.rejectActiveByTeam(team.getId(), "竞赛报名已截止,岗位已关闭,申请自动失效");
        String title = "申请已自动失效";
        String content = "「" + competition.getName() + "」报名已截止,「" + team.getName() + "」停止招募,你的入队申请已自动失效";
        for (Application application : actives) {
            notificationService.send(application.getUserId(), NotificationType.APPLICATION, title, content);
        }
    }

    private Team requireTeam(Long teamId) {
        Team team = teamRepository.findById(teamId);
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        return team;
    }

    private void requireLeader(Team team, Long userId) {
        if (!team.getLeaderId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队负责人可执行该操作");
        }
    }
}
