package com.competition.team.controller;

import com.competition.team.common.PageResult;
import com.competition.team.common.Result;
import com.competition.team.dto.request.BindTeacherRequest;
import com.competition.team.dto.request.CreateTeamRequest;
import com.competition.team.dto.request.RespondTransferRequest;
import com.competition.team.dto.request.TransferLeaderRequest;
import com.competition.team.dto.request.UpdateMemberRoleRequest;
import com.competition.team.dto.request.UpdateTeamRequest;
import com.competition.team.dto.response.LeadershipTransferView;
import com.competition.team.dto.response.MemberView;
import com.competition.team.dto.response.RecruitmentDiagnostic;
import com.competition.team.dto.response.StableMatchView;
import com.competition.team.dto.response.TeacherGuideView;
import com.competition.team.dto.response.TeamDetailResponse;
import com.competition.team.dto.response.TeamView;
import com.competition.team.entity.enums.TeamStatus;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.security.RoleGuard;
import com.competition.team.service.interfaces.RecruitmentService;
import com.competition.team.service.interfaces.StableMatchService;
import com.competition.team.service.interfaces.TeacherGuideService;
import com.competition.team.service.interfaces.TeamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 团队管理接口 */
@RestController
@RequestMapping("/api/v1/teams")
@RequiredArgsConstructor
public class TeamController {

    private final TeamService teamService;
    private final RecruitmentService recruitmentService;
    private final StableMatchService stableMatchService;
    private final TeacherGuideService teacherGuideService;
    private final AuthenticationFacade authenticationFacade;
    private final RoleGuard roleGuard;

    @PostMapping
    public Result<TeamView> create(@Valid @RequestBody CreateTeamRequest request) {
        return Result.success("创建成功",
                teamService.create(authenticationFacade.getCurrentUserId(), request));
    }

    @GetMapping
    public Result<PageResult<TeamView>> list(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) TeamStatus status,
                                             @RequestParam(required = false) String type,
                                             @RequestParam(required = false) Long competitionId,
                                             @RequestParam(required = false) String category,
                                             @RequestParam(required = false) Integer pageNum,
                                             @RequestParam(required = false) Integer pageSize) {
        return Result.success(teamService.page(keyword, status, type, competitionId, category, pageNum, pageSize));
    }

    @GetMapping("/my-created")
    public Result<List<TeamView>> myCreated() {
        return Result.success(teamService.myCreated(authenticationFacade.getCurrentUserId()));
    }

    @GetMapping("/my-joined")
    public Result<List<TeamView>> myJoined() {
        return Result.success(teamService.myJoined(authenticationFacade.getCurrentUserId()));
    }

    /** 教师视角:我指导的团队 */
    @GetMapping("/my-guided")
    public Result<List<TeamView>> myGuided() {
        roleGuard.requireTeacher();
        return Result.success(teamService.myGuided(authenticationFacade.getCurrentUserId()));
    }

    /** 负责人绑定指导教师 */
    @PutMapping("/{id}/teacher")
    public Result<TeamView> bindTeacher(@PathVariable Long id,
                                        @Valid @RequestBody BindTeacherRequest request) {
        return Result.success("指导教师已绑定",
                teamService.bindTeacher(authenticationFacade.getCurrentUserId(), id, request.teacherId()));
    }

    /** 负责人解绑指导教师 */
    @DeleteMapping("/{id}/teacher")
    public Result<TeamView> unbindTeacher(@PathVariable Long id) {
        return Result.success("指导教师已解绑",
                teamService.unbindTeacher(authenticationFacade.getCurrentUserId(), id));
    }

    @GetMapping("/{id}")
    public Result<TeamDetailResponse> detail(@PathVariable Long id) {
        return Result.success(teamService.detail(id));
    }

    @PutMapping("/{id}")
    public Result<TeamView> update(@PathVariable Long id, @Valid @RequestBody UpdateTeamRequest request) {
        return Result.success("更新成功",
                teamService.update(authenticationFacade.getCurrentUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> dissolve(@PathVariable Long id) {
        teamService.dissolve(authenticationFacade.getCurrentUserId(), id);
        return Result.success("团队已解散", null);
    }

    @GetMapping("/{id}/members")
    public Result<List<MemberView>> members(@PathVariable Long id) {
        return Result.success(teamService.members(id));
    }

    @DeleteMapping("/{id}/members/{memberId}")
    public Result<Void> removeMember(@PathVariable Long id, @PathVariable Long memberId) {
        teamService.removeMember(authenticationFacade.getCurrentUserId(), id, memberId);
        return Result.success("已移除成员", null);
    }

    /** 负责人设置/取消副队长 */
    @PutMapping("/{id}/members/{memberId}/role")
    public Result<Void> updateMemberRole(@PathVariable Long id, @PathVariable Long memberId,
                                         @Valid @RequestBody UpdateMemberRoleRequest request) {
        teamService.updateMemberRole(authenticationFacade.getCurrentUserId(), id, memberId, request.role());
        return Result.success("角色已更新", null);
    }

    /** 负责人发起队长转让,需接任成员确认 */
    @PostMapping("/{id}/leader-transfer")
    public Result<LeadershipTransferView> requestLeaderTransfer(@PathVariable Long id,
                                                                @Valid @RequestBody TransferLeaderRequest request) {
        return Result.success("转让请求已发送", teamService.requestLeaderTransfer(
                authenticationFacade.getCurrentUserId(), id, request.targetUserId()));
    }

    /** 查看当前待确认的队长转让请求 */
    @GetMapping("/{id}/leader-transfer")
    public Result<LeadershipTransferView> pendingLeaderTransfer(@PathVariable Long id) {
        return Result.success(teamService.pendingLeaderTransfer(id, authenticationFacade.getCurrentUserId()));
    }

    /** 接任成员接受/拒绝队长转让 */
    @PutMapping("/{id}/leader-transfer/{transferId}")
    public Result<LeadershipTransferView> respondLeaderTransfer(@PathVariable Long id,
                                                                @PathVariable Long transferId,
                                                                @Valid @RequestBody RespondTransferRequest request) {
        return Result.success("已处理", teamService.respondLeaderTransfer(
                authenticationFacade.getCurrentUserId(), transferId, request.accept()));
    }

    /** 发起人取消队长转让 */
    @DeleteMapping("/{id}/leader-transfer/{transferId}")
    public Result<Void> cancelLeaderTransfer(@PathVariable Long id, @PathVariable Long transferId) {
        teamService.cancelLeaderTransfer(authenticationFacade.getCurrentUserId(), transferId);
        return Result.success("已取消转让", null);
    }

    /** 成员主动退出团队 */
    @PostMapping("/{id}/leave")
    public Result<Void> leave(@PathVariable Long id) {
        teamService.leaveTeam(authenticationFacade.getCurrentUserId(), id);
        return Result.success("已退出团队", null);
    }

    /** 招募诊断:申请量、转化率、候补与优化建议(负责人) */
    /** 指导教师候选:按与本团队岗位需求的方向契合度排序,可直接邀请 */
    @GetMapping("/{id}/teacher-candidates")
    public Result<List<TeacherGuideView>> teacherCandidates(@PathVariable Long id,
                                                           @RequestParam(required = false) String keyword) {
        return Result.success(teacherGuideService.recommend(
                authenticationFacade.getCurrentUserId(), id, keyword));
    }

    @GetMapping("/{id}/recruitment-diagnostics")
    public Result<List<RecruitmentDiagnostic>> diagnostics(@PathVariable Long id) {
        return Result.success(recruitmentService.diagnostics(
                authenticationFacade.getCurrentUserId(), id));
    }

    /** 双向志愿稳定匹配(负责人):按学生志愿与综合分给出稳定配对建议 */
    @GetMapping("/{id}/stable-match")
    public Result<StableMatchView> stableMatch(@PathVariable Long id) {
        return Result.success(stableMatchService.run(authenticationFacade.getCurrentUserId(), id));
    }
}
