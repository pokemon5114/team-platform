package com.competition.team.controller;

import com.competition.team.common.PageResult;
import com.competition.team.common.Result;
import com.competition.team.dto.request.BatchInvitationRequest;
import com.competition.team.dto.request.BindTeacherRequest;
import com.competition.team.dto.request.InvitationRequest;
import com.competition.team.dto.request.InvitationResponseRequest;
import com.competition.team.dto.response.BatchInviteResult;
import com.competition.team.dto.response.InvitationView;
import com.competition.team.dto.response.RecruitmentResponse;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.InvitationService;
import com.competition.team.service.interfaces.RecruitmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 邀请管理接口 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class InvitationController {

    private final InvitationService invitationService;
    private final RecruitmentService recruitmentService;
    private final AuthenticationFacade authenticationFacade;

    @PostMapping("/invitations")
    public Result<InvitationView> send(@Valid @RequestBody InvitationRequest request) {
        return Result.success("邀请已发送",
                invitationService.send(authenticationFacade.getCurrentUserId(), request));
    }

    /** 反向推荐/稳定匹配结果一键批量邀请 */
    @PostMapping("/invitations/batch")
    public Result<BatchInviteResult> batchSend(@Valid @RequestBody BatchInvitationRequest request) {
        BatchInviteResult result = invitationService.batchSend(
                authenticationFacade.getCurrentUserId(), request);
        return Result.success("已发送 " + result.getSent() + " 条邀请,跳过 " + result.getSkipped() + " 条", result);
    }

    @GetMapping("/invitations/my")
    public Result<PageResult<InvitationView>> my(@RequestParam(required = false) Integer pageNum,
                                                 @RequestParam(required = false) Integer pageSize) {
        return Result.success(
                invitationService.myInvitations(authenticationFacade.getCurrentUserId(), pageNum, pageSize));
    }

    /** 团队负责人邀请教师担任指导教师 */
    @PostMapping("/teams/{teamId}/teacher-invitations")
    public Result<InvitationView> inviteTeacher(@PathVariable Long teamId,
                                                @Valid @RequestBody BindTeacherRequest request) {
        return Result.success("指导邀请已发送", invitationService.inviteTeacher(
                authenticationFacade.getCurrentUserId(), teamId, request.teacherId()));
    }

    @PutMapping("/invitations/{id}/response")
    public Result<InvitationView> respond(@PathVariable Long id,
                                          @Valid @RequestBody InvitationResponseRequest request) {
        return Result.success("响应成功",
                invitationService.respond(authenticationFacade.getCurrentUserId(), id, request));
    }

    @GetMapping("/teams/{teamId}/recruitments")
    public Result<List<RecruitmentResponse>> teamRecruitments(@PathVariable Long teamId) {
        return Result.success(recruitmentService.listByTeam(teamId));
    }
}
