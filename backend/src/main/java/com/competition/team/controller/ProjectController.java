package com.competition.team.controller;

import com.competition.team.common.PageResult;
import com.competition.team.common.Result;
import com.competition.team.dto.request.CreateProjectRequest;
import com.competition.team.dto.request.UpdateProjectRequest;
import com.competition.team.dto.response.ProjectDetailResponse;
import com.competition.team.dto.response.ProjectResponse;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.security.RoleGuard;
import com.competition.team.service.interfaces.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 项目管理接口(含里程碑与任务子资源) */
@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;
    private final AuthenticationFacade authenticationFacade;
    private final RoleGuard roleGuard;

    @PostMapping
    public Result<ProjectResponse> create(@Valid @RequestBody CreateProjectRequest request) {
        return Result.success("创建成功",
                projectService.create(authenticationFacade.getCurrentUserId(), request));
    }

    /** 项目列表:教师仅可见所绑定团队的项目,学生仅可见本人参与的项目,管理员可见全部 */
    @GetMapping
    public Result<PageResult<ProjectResponse>> list(@RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) Integer pageNum,
                                                    @RequestParam(required = false) Integer pageSize) {
        if (roleGuard.isTeacher()) {
            var guided = projectService.listGuidedByTeacher(authenticationFacade.getCurrentUserId());
            return Result.success(PageResult.of(guided.size(), 1, Math.max(guided.size(), 1), guided));
        }
        if (roleGuard.isAdmin()) {
            return Result.success(projectService.page(keyword, status, pageNum, pageSize));
        }
        return Result.success(projectService.pageForMember(authenticationFacade.getCurrentUserId(),
                keyword, status, pageNum, pageSize));
    }

    /** 教师视角:我指导团队的项目 */
    @GetMapping("/my-guided")
    public Result<java.util.List<ProjectResponse>> myGuided() {
        roleGuard.requireTeacher();
        return Result.success(projectService.listGuidedByTeacher(authenticationFacade.getCurrentUserId()));
    }

    @GetMapping("/{id}")
    public Result<ProjectDetailResponse> detail(@PathVariable Long id) {
        return Result.success(projectService.detail(id));
    }

    /** 项目风险预警 */
    @GetMapping("/{id}/risk")
    public Result<com.competition.team.dto.response.ProjectRiskView> risk(@PathVariable Long id) {
        return Result.success(projectService.risk(id));
    }

    @PutMapping("/{id}")
    public Result<ProjectResponse> update(@PathVariable Long id, @Valid @RequestBody UpdateProjectRequest request) {
        return Result.success("更新成功",
                projectService.update(authenticationFacade.getCurrentUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        projectService.delete(authenticationFacade.getCurrentUserId(), id);
        return Result.success("项目已删除", null);
    }

    // ---------- 里程碑 ----------
    @PostMapping("/{id}/milestones")
    public Result<?> createMilestone(@PathVariable Long id,
                                     @Valid @RequestBody com.competition.team.dto.request.CreateMilestoneRequest request) {
        return Result.success("创建成功",
                projectService.createMilestone(authenticationFacade.getCurrentUserId(), id, request));
    }

    @GetMapping("/{id}/milestones")
    public Result<?> milestones(@PathVariable Long id) {
        return Result.success(projectService.listMilestones(id));
    }

    // ---------- 任务 ----------
    @PostMapping("/{id}/tasks")
    public Result<?> createTask(@PathVariable Long id,
                                @Valid @RequestBody com.competition.team.dto.request.CreateTaskRequest request) {
        return Result.success("创建成功",
                projectService.createTask(authenticationFacade.getCurrentUserId(), id, request));
    }

    @GetMapping("/{id}/tasks")
    public Result<?> tasks(@PathVariable Long id,
                           @RequestParam(required = false) Long assigneeId,
                           @RequestParam(required = false) String status) {
        return Result.success(projectService.listTasks(id, assigneeId, status));
    }
}
