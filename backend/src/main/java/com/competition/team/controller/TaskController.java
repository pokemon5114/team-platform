package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.request.AssignTaskRequest;
import com.competition.team.dto.request.CompleteTaskRequest;
import com.competition.team.dto.request.UpdateTaskRequest;
import com.competition.team.dto.response.TaskView;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 任务管理接口 */
@RestController
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final ProjectService projectService;
    private final AuthenticationFacade authenticationFacade;

    /** 我的待办:分配给我的任务(跨项目) */
    @GetMapping("/mine")
    public Result<List<TaskView>> mine(@RequestParam(required = false) String status) {
        return Result.success(projectService.listMyTasks(authenticationFacade.getCurrentUserId(), status));
    }

    @PutMapping("/{id}")
    public Result<TaskView> update(@PathVariable Long id, @Valid @RequestBody UpdateTaskRequest request) {
        return Result.success("更新成功",
                projectService.updateTask(authenticationFacade.getCurrentUserId(), id, request));
    }

    @PutMapping("/{id}/assign")
    public Result<TaskView> assign(@PathVariable Long id, @Valid @RequestBody AssignTaskRequest request) {
        return Result.success("分配成功",
                projectService.assignTask(authenticationFacade.getCurrentUserId(), id, request.assigneeId()));
    }

    /** 认领未分配任务 */
    @PutMapping("/{id}/claim")
    public Result<TaskView> claim(@PathVariable Long id) {
        return Result.success("认领成功",
                projectService.claimTask(authenticationFacade.getCurrentUserId(), id));
    }

    @PutMapping("/{id}/complete")
    public Result<TaskView> complete(@PathVariable Long id,
                                     @RequestBody(required = false) CompleteTaskRequest request) {
        return Result.success("任务已完成",
                projectService.completeTask(authenticationFacade.getCurrentUserId(), id,
                        request == null ? null : request.outcome()));
    }
}
