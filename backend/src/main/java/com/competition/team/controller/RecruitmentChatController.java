package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.request.ChatInteractionRequest;
import com.competition.team.dto.request.ChatInteractionRespondRequest;
import com.competition.team.dto.request.RecruitmentChatSendRequest;
import com.competition.team.dto.response.ChatInteractionView;
import com.competition.team.dto.response.RecruitmentChatMessageView;
import com.competition.team.dto.response.RecruitmentChatView;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.ChatInteractionService;
import com.competition.team.service.interfaces.NotificationService;
import com.competition.team.service.interfaces.RecruitmentChatService;
import com.competition.team.ws.RecruitmentChatSocketHandler;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 候选人沟通接口:学生与团队负责人围绕招募岗位的在线对话
 */
@RestController
@RequestMapping("/api/v1/recruitment-chats")
@RequiredArgsConstructor
public class RecruitmentChatController {

    private final RecruitmentChatService recruitmentChatService;
    private final ChatInteractionService chatInteractionService;
    private final NotificationService notificationService;
    private final RecruitmentChatSocketHandler chatSocketHandler;
    private final AuthenticationFacade authenticationFacade;

    /** 我的会话列表 */
    @GetMapping
    public Result<List<RecruitmentChatView>> list() {
        return Result.success(recruitmentChatService.myChats(authenticationFacade.getCurrentUserId()));
    }

    /** 学生侧:打开某岗位的会话(不存在则创建) */
    @PostMapping("/open")
    public Result<Long> open(@RequestParam Long recruitmentId) {
        return Result.success("会话已建立",
                recruitmentChatService.open(authenticationFacade.getCurrentUserId(), recruitmentId));
    }

    /** 负责人侧:为某岗位的候选人建立会话 */
    @PostMapping("/open-with-candidate")
    public Result<Long> openWithCandidate(@RequestParam Long recruitmentId, @RequestParam Long studentId) {
        return Result.success("会话已建立",
                recruitmentChatService.openWithCandidate(authenticationFacade.getCurrentUserId(), recruitmentId, studentId));
    }

    /** 会话消息(按时间正序) */
    @GetMapping("/{chatId}/messages")
    public Result<List<RecruitmentChatMessageView>> messages(@PathVariable Long chatId) {
        return Result.success(recruitmentChatService.messages(authenticationFacade.getCurrentUserId(), chatId));
    }

    /** 发送消息 */
    @PostMapping("/{chatId}/messages")
    public Result<RecruitmentChatMessageView> send(@PathVariable Long chatId,
                                                    @Valid @RequestBody RecruitmentChatSendRequest request) {
        Long userId = authenticationFacade.getCurrentUserId();
        RecruitmentChatMessageView message = recruitmentChatService.send(userId, chatId, request);
        // 实时推送给对端,离线时通过通知兜底
        if (message.getPeerId() != null) {
            chatSocketHandler.pushToUser(message.getPeerId(), Map.of(
                    "event", "CHAT_MESSAGE",
                    "data", message));
            notificationService.send(message.getPeerId(), NotificationType.TEAM,
                    "收到一条新消息", abbreviate(message.getContent()));
        }
        return Result.success("发送成功", message);
    }

    /** 在候选人会话中发起视频面试 / 语音通话 / 屏幕共享 / 预约面试 */
    @PostMapping("/{chatId}/interactions")
    public Result<ChatInteractionView> startInteraction(@PathVariable Long chatId,
                                                         @Valid @RequestBody ChatInteractionRequest request) {
        return Result.success("互动请求已发送", chatInteractionService.startRecruitment(
                authenticationFacade.getCurrentUserId(), chatId, request));
    }

    /** 响应互动请求 */
    @PutMapping("/interactions/{interactionId}/response")
    public Result<ChatInteractionView> respondInteraction(@PathVariable Long interactionId,
                                                           @Valid @RequestBody ChatInteractionRespondRequest request) {
        return Result.success("已处理", chatInteractionService.respond(
                authenticationFacade.getCurrentUserId(), interactionId, request.accept()));
    }

    /** 取消我发起的互动请求 */
    @DeleteMapping("/interactions/{interactionId}")
    public Result<ChatInteractionView> cancelInteraction(@PathVariable Long interactionId) {
        return Result.success("互动请求已取消",
                chatInteractionService.cancel(authenticationFacade.getCurrentUserId(), interactionId));
    }

    /** 会话内的互动记录 */
    @GetMapping("/{chatId}/interactions")
    public Result<List<ChatInteractionView>> interactions(@PathVariable Long chatId) {
        return Result.success(chatInteractionService.listByChat(
                authenticationFacade.getCurrentUserId(), chatId, "RECRUITMENT"));
    }

    private String abbreviate(String content) {
        if (content == null) {
            return "";
        }
        return content.length() > 50 ? content.substring(0, 50) + "…" : content;
    }
}
