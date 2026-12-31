package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.request.UpdateMilestoneRequest;
import com.competition.team.entity.Milestone;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 里程碑管理接口 */
@RestController
@RequestMapping("/api/v1/milestones")
@RequiredArgsConstructor
public class MilestoneController {

    private final ProjectService projectService;
    private final AuthenticationFacade authenticationFacade;

    @PutMapping("/{id}")
    public Result<Milestone> update(@PathVariable Long id, @Valid @RequestBody UpdateMilestoneRequest request) {
        return Result.success("更新成功",
                projectService.updateMilestone(authenticationFacade.getCurrentUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        projectService.deleteMilestone(authenticationFacade.getCurrentUserId(), id);
        return Result.success("里程碑已删除", null);
    }
}
