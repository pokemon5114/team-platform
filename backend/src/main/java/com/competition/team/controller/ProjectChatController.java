package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.request.TeamChatSendRequest;
import com.competition.team.dto.response.TeamChatMessageView;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.TeamChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 项目团队群聊接口:团队成员均可查看与发言 */
@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
public class ProjectChatController {

    private final TeamChatService teamChatService;
    private final AuthenticationFacade authenticationFacade;

    @GetMapping("/{projectId}/chat")
    public Result<List<TeamChatMessageView>> list(@PathVariable Long projectId) {
        return Result.success(teamChatService.list(authenticationFacade.getCurrentUserId(), projectId));
    }

    @PostMapping("/{projectId}/chat")
    public Result<TeamChatMessageView> send(@PathVariable Long projectId,
                                            @Valid @RequestBody TeamChatSendRequest request) {
        return Result.success("发送成功",
                teamChatService.send(authenticationFacade.getCurrentUserId(), projectId, request));
    }
}
