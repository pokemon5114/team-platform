package com.competition.team.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 通知实时推送:按用户维护连接,新通知即时下发
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationSocketHandler extends TextWebSocketHandler {

    public static final String ATTR_USER_ID = "userId";

    private final ObjectMapper objectMapper;

    /** userId -> 该用户的全部连接(支持多端登录) */
    private final Map<Long, Set<WebSocketSession>> sessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Object userId = session.getAttributes().get(ATTR_USER_ID);
        if (userId == null) {
            session.close(CloseStatus.NOT_ACCEPTABLE.withReason("未认证"));
            return;
        }
        Long uid = Long.valueOf(userId.toString());
        sessions.computeIfAbsent(uid, k -> ConcurrentHashMap.newKeySet()).add(session);
        log.debug("WebSocket 已连接: userId={}, 当前连接数={}", uid, sessions.get(uid).size());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        remove(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("WebSocket 异常: {}", exception.getMessage());
        remove(session);
    }

    /** 向指定用户推送消息 */
    public void pushToUser(Long userId, Object payload) {
        Set<WebSocketSession> userSessions = sessions.get(userId);
        if (userSessions == null || userSessions.isEmpty()) {
            return;
        }
        String text;
        try {
            text = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            log.warn("通知序列化失败: {}", e.getMessage());
            return;
        }
        TextMessage message = new TextMessage(text);
        for (WebSocketSession session : userSessions) {
            if (!session.isOpen()) {
                remove(session);
                continue;
            }
            try {
                synchronized (session) {
                    session.sendMessage(message);
                }
            } catch (IOException e) {
                log.debug("推送失败,关闭连接: {}", e.getMessage());
                remove(session);
            }
        }
    }

    /** 当前在线用户数 */
    public int onlineCount() {
        return sessions.size();
    }

    private void remove(WebSocketSession session) {
        Object userId = session.getAttributes().get(ATTR_USER_ID);
        if (userId == null) {
            return;
        }
        Long uid = Long.valueOf(userId.toString());
        Set<WebSocketSession> userSessions = sessions.get(uid);
        if (userSessions != null) {
            userSessions.remove(session);
            if (userSessions.isEmpty()) {
                sessions.remove(uid);
            }
        }
    }
}
