package com.competition.team.service.impl;

import com.competition.team.common.PageResult;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.PageUtils;
import com.competition.team.dto.request.BatchInvitationRequest;
import com.competition.team.dto.request.InvitationRequest;
import com.competition.team.dto.request.InvitationResponseRequest;
import com.competition.team.dto.response.BatchInviteResult;
import com.competition.team.dto.response.InvitationView;
import com.competition.team.entity.Invitation;
import com.competition.team.entity.Team;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.InvitationStatus;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.entity.enums.TeamStatus;
import com.competition.team.entity.enums.UserRole;
import com.competition.team.repository.InvitationRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.TeamMemberRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.InvitationService;
import com.competition.team.service.interfaces.NotificationService;
import com.competition.team.service.interfaces.SystemConfigService;
import com.competition.team.service.interfaces.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InvitationServiceImpl implements InvitationService {

    /** 邀请有效期(天) */
    private static final int EXPIRE_DAYS = 7;

    private final InvitationRepository invitationRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;
    private final RecruitmentRepository recruitmentRepository;
    private final TeamService teamService;
    private final NotificationService notificationService;
    private final SystemConfigService systemConfigService;

    @Override
    @Transactional
    public InvitationView send(Long userId, InvitationRequest request) {
        invitationRepository.expireOverdue();
        Team team = teamRepository.findById(request.teamId());
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (!team.getLeaderId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队负责人可发送邀请");
        }
        if (team.getStatus() != TeamStatus.RECRUITING) {
            throw BusinessException.of(ErrorCode.CONFLICT, "团队不在招募状态,无法发送邀请");
        }
        User invitee = userRepository.findById(request.userId());
        if (invitee == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "被邀请用户不存在");
        }
        // 邀请只面向学生,教师/管理员不能作为团队成员加入
        if (invitee.getRole() != UserRole.STUDENT && invitee.getRole() != UserRole.LEADER) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅可邀请学生加入团队,教师请通过绑定指导教师加入");
        }
        if (invitee.getId().equals(userId)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "不能邀请自己");
        }
        if (teamMemberRepository.findByTeamAndUser(team.getId(), invitee.getId()) != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该用户已是团队成员");
        }
        int maxActiveTeams = Math.max(1, systemConfigService.getInt("team.max.active"));
        if (teamMemberRepository.countActiveTeamsByUser(invitee.getId()) >= maxActiveTeams) {
            throw BusinessException.of(ErrorCode.CONFLICT,
                    maxActiveTeams <= 1 ? "该用户已加入其他团队,无法重复邀请"
                            : "该用户已达同时在队上限(" + maxActiveTeams + " 个),无法邀请");
        }
        if (invitationRepository.findPendingByTeamAndUser(team.getId(), invitee.getId()) != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "已向该用户发送过邀请,等待对方处理");
        }
        if (request.recruitmentId() != null) {
            var recruitment = recruitmentRepository.findById(request.recruitmentId());
            if (recruitment == null || !recruitment.getTeamId().equals(team.getId())) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "关联招募岗位不属于该团队");
            }
        }
        Invitation invitation = new Invitation();
        invitation.setTeamId(team.getId());
        invitation.setUserId(invitee.getId());
        invitation.setRecruitmentId(request.recruitmentId());
        invitation.setMessage(request.message());
        invitation.setStatus(InvitationStatus.PENDING);
        invitation.setExpireTime(LocalDateTime.now().plusDays(EXPIRE_DAYS));
        invitationRepository.insert(invitation);

        notificationService.send(invitee.getId(), NotificationType.INVITATION, "收到入队邀请",
                "团队「" + team.getName() + "」负责人向你发出了入队邀请"
                        + (request.message() == null || request.message().isBlank() ? "" : ":" + request.message()));
        return invitationRepository.findViewById(invitation.getId());
    }

    @Override
    @Transactional
    public InvitationView inviteTeacher(Long userId, Long teamId, Long teacherId) {
        invitationRepository.expireOverdue();
        Team team = teamRepository.findById(teamId);
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (!team.getLeaderId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队负责人可邀请指导教师");
        }
        User teacher = userRepository.findById(teacherId);
        if (teacher == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "教师不存在");
        }
        if (teacher.getRole() != UserRole.TEACHER) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "该用户不是指导教师");
        }
        if (teacherId.equals(team.getTeacherId())) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该教师已是本团队指导教师");
        }
        if (invitationRepository.findPendingByTeamAndUser(teamId, teacherId) != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "已向该教师发送过邀请,等待对方处理");
        }
        Invitation invitation = new Invitation();
        invitation.setTeamId(teamId);
        invitation.setUserId(teacherId);
        invitation.setMessage("邀请你担任团队「" + team.getName() + "」的指导教师");
        invitation.setStatus(InvitationStatus.PENDING);
        invitation.setExpireTime(LocalDateTime.now().plusDays(EXPIRE_DAYS));
        invitationRepository.insert(invitation);

        notificationService.send(teacherId, NotificationType.TEAM, "收到团队指导邀请",
                "团队「" + team.getName() + "」负责人邀请你担任指导教师,请在「我的邀请」中处理");
        return invitationRepository.findViewById(invitation.getId());
    }

    @Override
    @Transactional
    public BatchInviteResult batchSend(Long userId, BatchInvitationRequest request) {
        BatchInviteResult result = new BatchInviteResult();
        for (Long inviteeId : request.userIds()) {
            try {
                send(userId, new InvitationRequest(request.teamId(), inviteeId,
                        request.recruitmentId(), request.message()));
                result.setSent(result.getSent() + 1);
            } catch (BusinessException e) {
                result.setSkipped(result.getSkipped() + 1);
                result.getMessages().add(e.getMessage());
            }
        }
        return result;
    }

    @Override
    public PageResult<InvitationView> myInvitations(Long userId, Integer pageNum, Integer pageSize) {
        invitationRepository.expireOverdue();
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        long total = invitationRepository.countByUserId(userId);
        List<InvitationView> list = invitationRepository.pageByUserId(userId, PageUtils.offset(num, size), size);
        return PageResult.of(total, num, size, list);
    }

    @Override
    @Transactional
    public InvitationView respond(Long userId, Long invitationId, InvitationResponseRequest request) {
        Invitation invitation = invitationRepository.findById(invitationId);
        if (invitation == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "邀请不存在");
        }
        if (!invitation.getUserId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "只能处理发给自己的邀请");
        }
        if (invitation.getStatus() == InvitationStatus.PENDING
                && invitation.getExpireTime() != null
                && invitation.getExpireTime().isBefore(LocalDateTime.now())) {
            invitationRepository.updateStatus(invitationId, InvitationStatus.EXPIRED.name());
            throw BusinessException.of(ErrorCode.CONFLICT, "邀请已超过 7 天有效期,无法处理");
        }
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该邀请已处理");
        }
        Team team = teamRepository.findById(invitation.getTeamId());
        User invitee = userRepository.findById(userId);

        // 教师收到的邀请为「担任指导教师」,接受后完成团队绑定
        if (invitee.getRole() == UserRole.TEACHER) {
            if (Boolean.TRUE.equals(request.accept())) {
                teamService.bindTeacher(team.getLeaderId(), team.getId(), userId);
                invitationRepository.updateStatus(invitationId, InvitationStatus.ACCEPTED.name());
            } else {
                invitationRepository.updateStatus(invitationId, InvitationStatus.REJECTED.name());
                notificationService.send(team.getLeaderId(), NotificationType.INVITATION, "指导邀请被拒绝",
                        invitee.getRealName() + " 拒绝了担任「" + team.getName() + "」指导教师的邀请");
            }
            return invitationRepository.findViewById(invitationId);
        }

        if (Boolean.TRUE.equals(request.accept())) {
            if (team.getStatus() == TeamStatus.CLOSED) {
                throw BusinessException.of(ErrorCode.CONFLICT, "团队已关闭,无法加入");
            }
            teamService.addMember(team.getId(), userId);
            invitationRepository.updateStatus(invitationId, InvitationStatus.ACCEPTED.name());
            notificationService.send(team.getLeaderId(), NotificationType.INVITATION, "邀请已被接受",
                    invitee.getRealName() + " 已接受加入「" + team.getName() + "」的邀请");
        } else {
            invitationRepository.updateStatus(invitationId, InvitationStatus.REJECTED.name());
            notificationService.send(team.getLeaderId(), NotificationType.INVITATION, "邀请被拒绝",
                    invitee.getRealName() + " 拒绝了加入「" + team.getName() + "」的邀请");
        }
        return invitationRepository.findViewById(invitationId);
    }
}
