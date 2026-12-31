package com.competition.team.ws;

import com.competition.team.entity.DirectChat;
import com.competition.team.entity.RecruitmentChat;
import com.competition.team.repository.DirectChatRepository;
import com.competition.team.repository.RecruitmentChatRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 候选人沟通实时通道:/ws/chat?token=xxx
 *
 * <p>与通知通道(/ws/notification)相互独立,新消息即时送达对端在线端。
 *
 * <p>除服务端推送外,本通道还接收客户端上行帧,用于视频通话 / 语音通话 / 屏幕共享的
 * WebRTC 信令转发(CALL_SIGNAL)。信令只在对端确为同一会话的另一方时才转发,
 * 避免任何登录用户向任意用户发送信令。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecruitmentChatSocketHandler extends TextWebSocketHandler {

    public static final String ATTR_USER_ID = "userId";

    private static final String CALL_SIGNAL = "CALL_SIGNAL";

    private final ObjectMapper objectMapper;
    private final DirectChatRepository directChatRepository;
    private final RecruitmentChatRepository recruitmentChatRepository;

    /** userId -> 该用户的全部聊天连接 */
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
        log.debug("聊天通道已连接: userId={}", uid);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        remove(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        remove(session);
    }

    /**
     * 接收客户端上行帧。
     *
     * <p>目前只处理 CALL_SIGNAL:发起邀请、接听、拒绝、取消、挂断,
     * 以及 SDP offer/answer 与 ICE 候选。其余帧类型忽略,保持向后兼容。
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Long senderId = userIdOf(session);
        if (senderId == null) {
            return;
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(message.getPayload());
        } catch (Exception e) {
            log.debug("忽略无法解析的上行帧: {}", e.getMessage());
            return;
        }
        if (!CALL_SIGNAL.equals(root.path("event").asText())) {
            return;
        }
        JsonNode data = root.path("data");
        String chatKind = data.path("chatKind").asText("DIRECT").toUpperCase();
        long chatId = data.path("chatId").asLong(0L);
        String signalType = data.path("signalType").asText("");

        Long peerId = resolvePeer(chatKind, chatId, senderId);
        if (peerId == null) {
            sendToUser(senderId, frame("CALL_SIGNAL_FAILED",
                    Map.of("reason", "无权向该会话发送通话信令", "chatId", chatId)));
            return;
        }
        Map<String, Object> relay = new HashMap<>();
        relay.put("callId", data.path("callId").asText(""));
        relay.put("chatKind", chatKind);
        relay.put("chatId", chatId);
        relay.put("signalType", signalType);
        relay.put("fromUserId", senderId);
        relay.put("payload", data.path("payload"));
        // 手机上接听时用得到发起方姓名;信令里直接带上,避免对端再查一次
        relay.put("fromName", data.path("fromName").asText(""));

        boolean delivered = sendToUser(peerId, frame(CALL_SIGNAL, relay));
        if (!delivered && !"hangup".equals(signalType) && !"cancel".equals(signalType)) {
            // 对方不在线时立即告知,避免主叫一直停在「正在呼叫」
            sendToUser(senderId, frame("CALL_SIGNAL_FAILED",
                    Map.of("reason", "对方当前不在线", "callId", relay.get("callId"))));
        }
    }

    /** 信令对端:必须是该会话的另一名参与方 */
    private Long resolvePeer(String chatKind, long chatId, Long senderId) {
        if (chatId <= 0) {
            return null;
        }
        if ("DIRECT".equals(chatKind)) {
            DirectChat chat = directChatRepository.findById(chatId);
            if (chat == null) {
                return null;
            }
            if (chat.getUserAId().equals(senderId)) {
                return chat.getUserBId();
            }
            return chat.getUserBId().equals(senderId) ? chat.getUserAId() : null;
        }
        RecruitmentChat chat = recruitmentChatRepository.findById(chatId);
        if (chat == null) {
            return null;
        }
        if (chat.getStudentId().equals(senderId)) {
            return chat.getLeaderId();
        }
        return chat.getLeaderId().equals(senderId) ? chat.getStudentId() : null;
    }

    private Map<String, Object> frame(String event, Map<String, Object> data) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("event", event);
        payload.put("data", data);
        return payload;
    }

    /** 向指定用户推送聊天消息 */
    public void pushToUser(Long userId, Object payload) {
        sendToUser(userId, payload);
    }

    /** 向指定用户推送,返回是否至少送达一个在线连接 */
    public boolean sendToUser(Long userId, Object payload) {
        Set<WebSocketSession> userSessions = sessions.get(userId);
        if (userSessions == null || userSessions.isEmpty()) {
            return false;
        }
        String text;
        try {
            text = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            log.warn("聊天消息序列化失败: {}", e.getMessage());
            return false;
        }
        TextMessage message = new TextMessage(text);
        boolean delivered = false;
        for (WebSocketSession session : userSessions) {
            if (!session.isOpen()) {
                remove(session);
                continue;
            }
            try {
                synchronized (session) {
                    session.sendMessage(message);
                }
                delivered = true;
            } catch (IOException e) {
                log.debug("聊天消息推送失败: {}", e.getMessage());
                remove(session);
            }
        }
        return delivered;
    }

    /** 当前在线聊天用户数 */
    public int onlineCount() {
        return sessions.size();
    }

    private Long userIdOf(WebSocketSession session) {
        Object userId = session.getAttributes().get(ATTR_USER_ID);
        return userId == null ? null : Long.valueOf(userId.toString());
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
