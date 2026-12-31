package com.competition.team.service.interfaces;

import com.competition.team.common.PageResult;
import com.competition.team.dto.request.BatchInvitationRequest;
import com.competition.team.dto.request.InvitationRequest;
import com.competition.team.dto.request.InvitationResponseRequest;
import com.competition.team.dto.response.BatchInviteResult;
import com.competition.team.dto.response.InvitationView;

/**
 * 邀请服务
 */
public interface InvitationService {

    InvitationView send(Long userId, InvitationRequest request);

    /** 团队负责人邀请教师担任指导教师,教师确认后完成绑定 */
    InvitationView inviteTeacher(Long userId, Long teamId, Long teacherId);

    /** 批量邀请候选人,单条失败不影响其他邀请 */
    BatchInviteResult batchSend(Long userId, BatchInvitationRequest request);

    PageResult<InvitationView> myInvitations(Long userId, Integer pageNum, Integer pageSize);

    InvitationView respond(Long userId, Long invitationId, InvitationResponseRequest request);
}
