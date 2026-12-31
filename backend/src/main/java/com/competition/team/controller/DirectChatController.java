package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.request.ChatInteractionRequest;
import com.competition.team.dto.request.ChatInteractionRespondRequest;
import com.competition.team.dto.request.DirectChatOpenRequest;
import com.competition.team.dto.request.DirectChatSendRequest;
import com.competition.team.dto.response.ChatInteractionView;
import com.competition.team.dto.response.DirectChatMessageView;
import com.competition.team.dto.response.DirectChatView;
import com.competition.team.dto.response.DirectContactView;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.ChatInteractionService;
import com.competition.team.service.interfaces.DirectChatService;
import com.competition.team.service.interfaces.NotificationService;
import com.competition.team.ws.RecruitmentChatSocketHandler;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 私聊接口:任意两名用户之间的一对一沟通。
 *
 * <p>与招募岗位会话(/api/v1/recruitment-chats)相互独立:
 * 教师与管理员通过这里联系团队负责人和团队成员,
 * 项目群聊中点击对方姓名也会落到这里。
 */
@RestController
@RequestMapping("/api/v1/direct-chats")
@RequiredArgsConstructor
public class DirectChatController {

    private final DirectChatService directChatService;
    private final ChatInteractionService chatInteractionService;
    private final NotificationService notificationService;
    private final RecruitmentChatSocketHandler chatSocketHandler;
    private final AuthenticationFacade authenticationFacade;

    /** 我的私聊会话列表 */
    @GetMapping
    public Result<List<DirectChatView>> list() {
        return Result.success(directChatService.myChats(authenticationFacade.getCurrentUserId()));
    }

    /**
     * 可私聊联系人。
     *
     * <p>教师与管理员看到全部团队负责人与成员,学生与负责人只看到本团队的成员。
     */
    @GetMapping("/contacts")
    public Result<List<DirectContactView>> contacts(@RequestParam(required = false) String keyword) {
        return Result.success(directChatService.contacts(authenticationFacade.getCurrentUserId(), keyword));
    }

    /** 打开(或创建)与某个用户的私聊 */
    @PostMapping("/open")
    public Result<Long> open(@Valid @RequestBody DirectChatOpenRequest request) {
        return Result.success("会话已建立", directChatService.open(
                authenticationFacade.getCurrentUserId(), request.peerId(), request.scope()));
    }

    /** 会话消息(按时间正序) */
    @GetMapping("/{chatId}/messages")
    public Result<List<DirectChatMessageView>> messages(@PathVariable Long chatId) {
        return Result.success(directChatService.messages(authenticationFacade.getCurrentUserId(), chatId));
    }

    /** 发送消息 */
    @PostMapping("/{chatId}/messages")
    public Result<DirectChatMessageView> send(@PathVariable Long chatId,
                                              @Valid @RequestBody DirectChatSendRequest request) {
        Long userId = authenticationFacade.getCurrentUserId();
        DirectChatMessageView message = directChatService.send(userId, chatId, request);
        if (message.getPeerId() != null) {
            // 实时推送给对端,离线时通过通知兜底
            chatSocketHandler.pushToUser(message.getPeerId(), Map.of(
                    "event", "DIRECT_CHAT_MESSAGE",
                    "data", message));
            notificationService.send(message.getPeerId(), NotificationType.TEAM,
                    "收到一条新消息", abbreviate(message.getContent()));
        }
        return Result.success("发送成功", message);
    }

    /** 在私聊中发起视频面试 / 语音通话 / 屏幕共享 / 预约面试 */
    @PostMapping("/{chatId}/interactions")
    public Result<ChatInteractionView> startInteraction(@PathVariable Long chatId,
                                                         @Valid @RequestBody ChatInteractionRequest request) {
        return Result.success("互动请求已发送", chatInteractionService.startDirect(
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
                authenticationFacade.getCurrentUserId(), chatId, "DIRECT"));
    }

    private String abbreviate(String content) {
        if (content == null) {
            return "";
        }
        return content.length() > 50 ? content.substring(0, 50) + "…" : content;
    }
}
