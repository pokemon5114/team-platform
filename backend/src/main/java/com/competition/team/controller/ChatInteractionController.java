package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.response.ChatInteractionCapabilityView;
import com.competition.team.dto.response.ChatInteractionView;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.ChatInteractionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 聊天互动中心:与我相关的待处理互动请求(视频面试 / 通话 / 预约) */
@RestController
@RequestMapping("/api/v1/chat-interactions")
@RequiredArgsConstructor
public class ChatInteractionController {

    private final ChatInteractionService chatInteractionService;
    private final AuthenticationFacade authenticationFacade;

    /**
     * 当前用户在该会话里能否发起音视频互动。
     *
     * <p>视频面试、语音通话、屏幕共享与预约面试只允许团队负责人与指导教师发起,
     * 候选人对负责人只能文字沟通。前端据此隐藏入口,避免点开后才被拒绝。
     */
    @GetMapping("/capability")
    public Result<ChatInteractionCapabilityView> capability(@RequestParam String kind,
                                                            @RequestParam Long chatId) {
        return Result.success(chatInteractionService.capability(
                authenticationFacade.getCurrentUserId(), chatId, kind));
    }

    /** 待我处理的互动请求 */
    @GetMapping("/pending")
    public Result<List<ChatInteractionView>> pending() {
        return Result.success(chatInteractionService.listPending(authenticationFacade.getCurrentUserId()));
    }
}
