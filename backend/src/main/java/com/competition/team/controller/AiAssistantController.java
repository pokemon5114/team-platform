package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.request.AiChatRequest;
import com.competition.team.dto.response.AiChatMessageView;
import com.competition.team.dto.response.AiChatResponse;
import com.competition.team.dto.response.AiSessionView;
import com.competition.team.dto.response.KnowledgeChunkDetail;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.AiChatService;
import com.competition.team.service.interfaces.KnowledgeService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/** AI 助手接口(所有登录用户可用) */
@RestController
@RequestMapping("/api/v1/ai")
public class AiAssistantController {

    private final AiChatService aiChatService;
    private final KnowledgeService knowledgeService;
    private final AuthenticationFacade authenticationFacade;
    private final Executor aiStreamExecutor;

    public AiAssistantController(AiChatService aiChatService,
                                 KnowledgeService knowledgeService,
                                 AuthenticationFacade authenticationFacade,
                                 @Qualifier("aiStreamExecutor") Executor aiStreamExecutor) {
        this.aiChatService = aiChatService;
        this.knowledgeService = knowledgeService;
        this.authenticationFacade = authenticationFacade;
        this.aiStreamExecutor = aiStreamExecutor;
    }

    @PostMapping("/chat")
    public Result<AiChatResponse> chat(@RequestBody AiChatRequest request) {
        return Result.success(aiChatService.chat(authenticationFacade.getCurrentUserId(), request));
    }

    /** 流式问答:先取当前用户 id,再交给专用线程池推送 SSE 事件 */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@RequestBody AiChatRequest request) {
        Long userId = authenticationFacade.getCurrentUserId();
        SseEmitter emitter = new SseEmitter(120_000L);
        try {
            aiStreamExecutor.execute(() -> aiChatService.chatStream(userId, request, emitter));
        } catch (RejectedExecutionException e) {
            try {
                emitter.send(SseEmitter.event().data(
                        Map.of("type", "error", "message", "当前提问较多，请稍后重试"),
                        MediaType.APPLICATION_JSON));
            } catch (IOException ignored) {
                // 客户端已断开
            }
            emitter.complete();
        }
        return emitter;
    }

    @GetMapping("/messages")
    public Result<List<AiChatMessageView>> messages(@RequestParam(required = false) Long sessionId,
                                                    @RequestParam(required = false) Integer limit) {
        return Result.success(aiChatService.messages(authenticationFacade.getCurrentUserId(), sessionId, limit));
    }

    /** 会话列表(按最近更新时间倒序) */
    @GetMapping("/sessions")
    public Result<List<AiSessionView>> sessions() {
        return Result.success(aiChatService.sessions(authenticationFacade.getCurrentUserId()));
    }

    @DeleteMapping("/sessions/{id}")
    public Result<Void> deleteSession(@PathVariable Long id) {
        aiChatService.deleteSession(authenticationFacade.getCurrentUserId(), id);
        return Result.success("会话已删除", null);
    }

    /** 查看回答引用的知识片段原文(所有登录用户可用) */
    @GetMapping("/sources/{chunkId}")
    public Result<KnowledgeChunkDetail> source(@PathVariable Long chunkId) {
        return Result.success(knowledgeService.chunkDetail(chunkId));
    }

    @PutMapping("/messages/{id}/feedback")
    public Result<Void> feedback(@PathVariable Long id, @RequestParam(required = false) Integer feedback) {
        aiChatService.feedback(authenticationFacade.getCurrentUserId(), id, feedback);
        return Result.success("反馈已记录", null);
    }

    @DeleteMapping("/messages")
    public Result<Void> clear() {
        aiChatService.clear(authenticationFacade.getCurrentUserId());
        return Result.success("对话历史已清空", null);
    }

    @DeleteMapping("/messages/{id}")
    public Result<Void> deleteMessage(@PathVariable Long id) {
        aiChatService.deleteMessage(authenticationFacade.getCurrentUserId(), id);
        return Result.success("消息已删除", null);
    }
}
