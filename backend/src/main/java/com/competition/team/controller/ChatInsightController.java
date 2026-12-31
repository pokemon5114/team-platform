package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.response.ChatInsightView;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.ChatInsightService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 会话智能摘要接口:为当前会话生成摘要、关键词与快捷回复。
 *
 * <p>权限与会话消息一致,只有会话参与方可以调用。
 */
@RestController
@RequestMapping("/api/v1/chat-insight")
@RequiredArgsConstructor
public class ChatInsightController {

    private final ChatInsightService chatInsightService;
    private final AuthenticationFacade authenticationFacade;

    @GetMapping
    public Result<ChatInsightView> insight(@RequestParam String kind, @RequestParam Long chatId) {
        return Result.success(chatInsightService.insight(
                authenticationFacade.getCurrentUserId(), kind, chatId));
    }
}
