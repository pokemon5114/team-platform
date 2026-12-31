package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.request.ChatInteractionRequest;
import com.competition.team.dto.response.ChatInteractionCapabilityView;
import com.competition.team.dto.response.ChatInteractionView;
import com.competition.team.entity.ChatInteraction;
import com.competition.team.entity.RecruitmentChat;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.ChatInteractionStatus;
import com.competition.team.entity.enums.ChatInteractionType;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.entity.enums.UserRole;
import com.competition.team.repository.ChatInteractionRepository;
import com.competition.team.repository.RecruitmentChatRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.ChatInteractionService;
import com.competition.team.service.interfaces.DirectChatService;
import com.competition.team.service.interfaces.NotificationService;
import com.competition.team.ws.RecruitmentChatSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 聊天互动服务实现。
 *
 * <p>互动请求沿用聊天通道(/ws/chat)的实时推送机制,
 * 发起后对端在线时立即收到「互动请求」事件,离线时回落到站内通知。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatInteractionServiceImpl implements ChatInteractionService {

    private static final int LIST_LIMIT = 50;

    private final ChatInteractionRepository chatInteractionRepository;
    private final RecruitmentChatRepository recruitmentChatRepository;
    private final DirectChatService directChatService;
    private final NotificationService notificationService;
    private final RecruitmentChatSocketHandler chatSocketHandler;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public ChatInteractionView startDirect(Long userId, Long chatId, ChatInteractionRequest request) {
        Long peerId = directChatService.requireParticipant(userId, chatId);
        return start(userId, peerId, chatId, "DIRECT", request);
    }

    @Override
    @Transactional
    public ChatInteractionView startRecruitment(Long userId, Long chatId, ChatInteractionRequest request) {
        RecruitmentChat chat = recruitmentChatRepository.findById(chatId);
        if (chat == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "会话不存在");
        }
        if (!chat.getStudentId().equals(userId) && !chat.getLeaderId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "无权在该会话发起互动");
        }
        Long peerId = chat.getStudentId().equals(userId) ? chat.getLeaderId() : chat.getStudentId();
        return start(userId, peerId, chatId, "RECRUITMENT", request);
    }

    @Override
    @Transactional
    public ChatInteractionView respond(Long userId, Long interactionId, boolean accept) {
        ChatInteraction interaction = chatInteractionRepository.findById(interactionId);
        if (interaction == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "互动请求不存在");
        }
        if (!interaction.getPeerId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "只能处理发给自己的互动请求");
        }
        if (interaction.getStatus() != null && !ChatInteractionStatus.PENDING.name().equals(interaction.getStatus())) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该互动请求已处理");
        }
        if (isExpired(interaction)) {
            chatInteractionRepository.updateStatus(interactionId, ChatInteractionStatus.EXPIRED.name());
            throw BusinessException.of(ErrorCode.CONFLICT, "该互动请求已过期");
        }
        chatInteractionRepository.updateStatus(interactionId,
                accept ? ChatInteractionStatus.ACCEPTED.name() : ChatInteractionStatus.REJECTED.name());

        ChatInteractionType type = ChatInteractionType.of(interaction.getType());
        String typeLabel = type == null ? "互动" : type.getLabel();
        notificationService.send(interaction.getInitiatorId(), NotificationType.TEAM,
                accept ? typeLabel + "已接受" : typeLabel + "被拒绝",
                realNameOf(userId) + (accept ? " 接受了你的" + typeLabel + "请求"
                        : " 拒绝了你的" + typeLabel + "请求"));
        ChatInteractionView view = fillLabel(chatInteractionRepository.findViewById(interactionId));
        // 接受后立即推给发起方:前端据此自动接通摄像头 / 麦克风,而不是停在「已接受」没有任何下文
        chatSocketHandler.pushToUser(interaction.getInitiatorId(), Map.of(
                "event", "CHAT_INTERACTION_RESPONDED",
                "data", view));
        return view;
    }

    @Override
    @Transactional
    public ChatInteractionView cancel(Long userId, Long interactionId) {
        ChatInteraction interaction = chatInteractionRepository.findById(interactionId);
        if (interaction == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "互动请求不存在");
        }
        if (!interaction.getInitiatorId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "只能取消自己发起的互动请求");
        }
        if (!ChatInteractionStatus.PENDING.name().equals(interaction.getStatus())) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该互动请求已处理");
        }
        chatInteractionRepository.updateStatus(interactionId, ChatInteractionStatus.CANCELLED.name());
        return fillLabel(chatInteractionRepository.findViewById(interactionId));
    }

    @Override
    public List<ChatInteractionView> listByChat(Long userId, Long chatId, String chatKind) {
        if ("DIRECT".equalsIgnoreCase(chatKind)) {
            directChatService.requireParticipant(userId, chatId);
        } else {
            RecruitmentChat chat = recruitmentChatRepository.findById(chatId);
            if (chat == null) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "会话不存在");
            }
            if (!chat.getStudentId().equals(userId) && !chat.getLeaderId().equals(userId)) {
                throw BusinessException.of(ErrorCode.FORBIDDEN, "无权查看该会话");
            }
        }
        // 预约时间已过的待处理请求在这里一并置为过期,避免会话里一直显示「待响应」
        chatInteractionRepository.expireOverdue();
        return fillLabels(chatInteractionRepository.findByChat(chatId, chatKind.toUpperCase(), LIST_LIMIT));
    }

    @Override
    public List<ChatInteractionView> listPending(Long userId) {
        chatInteractionRepository.expireOverdue();
        return fillLabels(chatInteractionRepository.findPendingForUser(userId, LIST_LIMIT));
    }

    /** SQL 视图里不带类型中文名,统一在这里回填,避免各调用点各写一遍 */
    private List<ChatInteractionView> fillLabels(List<ChatInteractionView> views) {
        if (views != null) {
            views.forEach(this::fillLabel);
        }
        return views;
    }

    @Override
    public ChatInteractionCapabilityView capability(Long userId, Long chatId, String chatKind) {
        if ("RECRUITMENT".equalsIgnoreCase(chatKind)) {
            RecruitmentChat chat = recruitmentChatRepository.findById(chatId);
            if (chat == null) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "会话不存在");
            }
            if (!chat.getStudentId().equals(userId) && !chat.getLeaderId().equals(userId)) {
                throw BusinessException.of(ErrorCode.FORBIDDEN, "无权查看该会话");
            }
        } else {
            directChatService.requireParticipant(userId, chatId);
        }
        boolean can = canInitiate(userId, chatId, chatKind);
        return new ChatInteractionCapabilityView(can, can ? null : initiateDeniedHint(userId, chatKind));
    }

    private ChatInteractionView fillLabel(ChatInteractionView view) {
        if (view != null) {
            ChatInteractionType type = ChatInteractionType.of(view.getType());
            view.setTypeLabel(type == null ? "互动" : type.getLabel());
        }
        return view;
    }

    /**
     * 谁能发起音视频互动。
     *
     * <p>视频面试、语音通话、屏幕共享与预约面试只允许团队负责人与指导教师发起;
     * 候选人对负责人只能文字沟通。岗位会话里以该会话的负责人一侧为准,
     * 即使候选人本人是其他团队的负责人,也不在本岗位会话里发起音视频。
     * 管理员只做平台管理与文字沟通,不参与面试与通话。
     */
    private boolean canInitiate(Long userId, Long chatId, String chatKind) {
        if ("RECRUITMENT".equalsIgnoreCase(chatKind)) {
            RecruitmentChat chat = recruitmentChatRepository.findById(chatId);
            return chat != null && chat.getLeaderId().equals(userId);
        }
        User user = userRepository.findById(userId);
        UserRole role = user == null ? null : user.getRole();
        return role == UserRole.LEADER || role == UserRole.TEACHER;
    }

    /** 不能发起时的提示语,前后端共用同一套说法 */
    private String initiateDeniedHint(Long userId, String chatKind) {
        if ("RECRUITMENT".equalsIgnoreCase(chatKind)) {
            return "候选人可以先文字沟通,视频、语音与预约面试由团队负责人发起";
        }
        User user = userRepository.findById(userId);
        if (user != null && user.getRole() == UserRole.ADMIN) {
            return "管理员负责平台管理,可通过文字与任意账号沟通";
        }
        return "视频、语音与预约面试由团队负责人或指导教师发起,你可以先用文字沟通";
    }

    /** 发起互动请求的公共逻辑 */
    private ChatInteractionView start(Long userId, Long peerId, Long chatId, String chatKind,
                                      ChatInteractionRequest request) {
        ChatInteractionType type = ChatInteractionType.of(request.type());
        if (type == null) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "不支持的互动类型");
        }
        if (!canInitiate(userId, chatId, chatKind)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, initiateDeniedHint(userId, chatKind));
        }
        if (type == ChatInteractionType.INTERVIEW) {
            if (request.scheduleAt() == null) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "预约面试需要选择时间");
            }
            if (request.scheduleAt().isBefore(LocalDateTime.now().minusMinutes(1))) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "预约时间不能早于当前时间");
            }
        }
        ChatInteraction pending = chatInteractionRepository.findPending(chatId, chatKind, userId, peerId, type.name());
        if (pending != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "已向对方发起过" + type.getLabel() + ",等待对方处理");
        }
        ChatInteraction interaction = new ChatInteraction();
        interaction.setChatId(chatId);
        interaction.setChatKind(chatKind);
        interaction.setInitiatorId(userId);
        interaction.setPeerId(peerId);
        interaction.setType(type.name());
        interaction.setTitle(request.title() == null || request.title().isBlank()
                ? type.getLabel() : request.title().trim());
        interaction.setStatus(ChatInteractionStatus.PENDING.name());
        interaction.setScheduleAt(type == ChatInteractionType.INTERVIEW ? request.scheduleAt() : null);
        chatInteractionRepository.insert(interaction);

        ChatInteractionView view = fillLabel(chatInteractionRepository.findViewById(interaction.getId()));
        // 实时推送给对端,离线时通过通知兜底
        chatSocketHandler.pushToUser(peerId, Map.of(
                "event", "CHAT_INTERACTION",
                "data", view));
        notificationService.send(peerId, NotificationType.TEAM,
                "收到" + type.getLabel() + "请求",
                realNameOf(userId) + " 发起了一个" + type.getLabel()
                        + (interaction.getScheduleAt() == null ? ""
                        : ",约定时间:" + interaction.getScheduleAt().toLocalDate() + " "
                        + String.format("%02d:%02d", interaction.getScheduleAt().getHour(),
                        interaction.getScheduleAt().getMinute())));
        return view;
    }

    /** 预约面试时间已过则视为过期 */
    private boolean isExpired(ChatInteraction interaction) {
        return interaction.getScheduleAt() != null && interaction.getScheduleAt().isBefore(LocalDateTime.now());
    }

    private String realNameOf(Long userId) {
        User user = userRepository.findById(userId);
        return user == null ? "对方" : user.getRealName();
    }
}
