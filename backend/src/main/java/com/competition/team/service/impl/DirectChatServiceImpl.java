package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.request.DirectChatSendRequest;
import com.competition.team.dto.response.DirectChatMessageView;
import com.competition.team.dto.response.DirectChatView;
import com.competition.team.dto.response.DirectContactView;
import com.competition.team.dto.response.TeamView;
import com.competition.team.entity.DirectChat;
import com.competition.team.entity.DirectChatMessage;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.UserRole;
import com.competition.team.repository.DirectChatRepository;
import com.competition.team.repository.DirectContactRepository;
import com.competition.team.repository.TeamMemberRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.DirectChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 私聊服务实现:任意两名用户之间的一对一沟通。
 *
 * <p>会话按「较小的用户 id 在前」规范化存储,保证同一对用户始终复用同一条会话,
 * 避免重复建会话导致消息分散。
 */
@Service
@RequiredArgsConstructor
public class DirectChatServiceImpl implements DirectChatService {

    /** 单会话最多回看多少条消息 */
    private static final int RECENT_LIMIT = 100;

    private final DirectChatRepository directChatRepository;
    private final DirectContactRepository directContactRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;

    @Override
    public List<DirectChatView> myChats(Long userId) {
        List<DirectChatView> chats = directChatRepository.findChatsByUser(userId);
        for (DirectChatView chat : chats) {
            Long peerId = peerOf(chat, userId);
            chat.setPeerId(peerId);
            User peer = userRepository.findById(peerId);
            chat.setPeerName(peer == null ? "用户" : peer.getRealName());
            chat.setPeerRole(peer == null ? null : (peer.getRole() == null ? null : peer.getRole().name()));
            chat.setPeerTitle(titleOf(peerId));
        }
        return chats;
    }

    @Override
    @Transactional
    public Long open(Long userId, Long peerId, String scope) {
        if (peerId == null) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "请选择要沟通的用户");
        }
        if (peerId.equals(userId)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "不能与自己私聊");
        }
        User peer = userRepository.findById(peerId);
        if (peer == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "对方用户不存在");
        }
        long a = Math.min(userId, peerId);
        long b = Math.max(userId, peerId);
        DirectChat existing = directChatRepository.findByPair(a, b);
        // 已建立的会话继续可用,不受后续团队变动影响
        if (existing != null) {
            return existing.getId();
        }
        if (!canInitiate(userId, peer)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "只能联系本团队成员或指导本团队的教师");
        }
        DirectChat chat = new DirectChat();
        chat.setUserAId(a);
        chat.setUserBId(b);
        chat.setScope(normalizeScope(scope));
        chat.setLastMessage("会话已建立");
        directChatRepository.insert(chat);
        return chat.getId();
    }

    /**
     * 能否向对方发起新会话。
     *
     * <p>教师与管理员可联系任何团队负责人及成员;其余用户只能联系与自己
     * 有共同团队的人,或自己所在团队的指导教师。通讯录本来就按这个范围展示,
     * 这里兜住「绕过通讯录直接调用接口」的情况。
     */
    private boolean canInitiate(Long userId, User peer) {
        User self = userRepository.findById(userId);
        if (self != null && (self.getRole() == UserRole.TEACHER || self.getRole() == UserRole.ADMIN)) {
            return true;
        }
        boolean teacherPeer = peer.getRole() == UserRole.TEACHER || peer.getRole() == UserRole.ADMIN;
        // 团队负责人要能在邀请前先联系候选指导教师,不受「已有共同团队」限制
        if (teacherPeer && directContactRepository.countLedTeams(userId) > 0) {
            return true;
        }
        List<Long> mine = directContactRepository.findMyTeamIds(userId);
        if (mine.isEmpty()) {
            return false;
        }
        if (teacherPeer) {
            List<Long> guided = directContactRepository.findGuidedTeamIds(peer.getId());
            return guided.stream().anyMatch(mine::contains);
        }
        return directContactRepository.findMyTeamIds(peer.getId()).stream().anyMatch(mine::contains);
    }

    @Override
    public List<DirectChatMessageView> messages(Long userId, Long chatId) {
        requireParticipant(userId, chatId);
        List<DirectChatMessageView> messages =
                new ArrayList<>(directChatRepository.findRecentMessages(chatId, RECENT_LIMIT));
        // 仓储按 id 倒序返回,界面按时间正序展示
        Collections.reverse(messages);
        directChatRepository.markReadByPeer(chatId, userId);
        return messages;
    }

    @Override
    @Transactional
    public DirectChatMessageView send(Long userId, Long chatId, DirectChatSendRequest request) {
        Long peerId = requireParticipant(userId, chatId);
        String content = request.content() == null ? "" : request.content().trim();
        if (content.isEmpty()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "消息内容不能为空");
        }
        DirectChatMessage message = new DirectChatMessage();
        message.setChatId(chatId);
        message.setSenderId(userId);
        message.setContent(content);
        directChatRepository.insertMessage(message);
        directChatRepository.touch(chatId, content);

        DirectChatMessageView view = new DirectChatMessageView();
        view.setId(message.getId());
        view.setChatId(chatId);
        view.setSenderId(userId);
        view.setSenderName(realNameOf(userId));
        view.setContent(content);
        view.setIsRead(Boolean.TRUE);
        view.setCreateTime(LocalDateTime.now());
        view.setPeerId(peerId);
        return view;
    }

    @Override
    public Long requireParticipant(Long userId, Long chatId) {
        DirectChat chat = directChatRepository.findById(chatId);
        if (chat == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "会话不存在");
        }
        if (!chat.getUserAId().equals(userId) && !chat.getUserBId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "无权查看该会话");
        }
        return chat.getUserAId().equals(userId) ? chat.getUserBId() : chat.getUserAId();
    }

    /**
     * 可私聊联系人。
     *
     * <p>教师与管理员可以看到全部团队负责人与成员,
     * 学生与负责人只能看到自己所在团队的成员。
     */
    @Override
    public List<DirectContactView> contacts(Long userId, String keyword) {
        User user = userRepository.findById(userId);
        // 管理员要能联系平台内的任意账号,包括已解散团队的成员与其他教师
        if (user != null && user.getRole() == UserRole.ADMIN) {
            return directContactRepository.findAllAccounts(keyword).stream()
                    .filter(contact -> !contact.getUserId().equals(userId))
                    .map(this::toContactView)
                    .toList();
        }
        boolean wide = user != null && user.getRole() == UserRole.TEACHER;
        List<Long> teamIds = wide ? List.of() : directContactRepository.findMyTeamIds(userId);
        List<DirectContactView> result = new ArrayList<>();
        List<DirectContactRepository.Contact> rows = new ArrayList<>(
                directContactRepository.findParticipants(teamIds, keyword));
        if (!wide) {
            // 让团队成员也能主动联系本团队的指导教师
            rows.addAll(directContactRepository.findGuidingTeachers(teamIds, keyword));
        }
        for (DirectContactRepository.Contact contact : rows) {
            if (contact.getUserId().equals(userId)) {
                continue;
            }
            result.add(toContactView(contact));
        }
        return result;
    }

    /** 联系人行转换为视图 */
    private DirectContactView toContactView(DirectContactRepository.Contact contact) {
        DirectContactView view = new DirectContactView();
        view.setUserId(contact.getUserId());
        view.setRealName(contact.getRealName());
        view.setRole(contact.getRole());
        view.setCollege(contact.getCollege());
        view.setTeamId(contact.getTeamId());
        view.setTeamName(contact.getTeamName());
        view.setMemberRole(contact.getMemberRole());
        view.setTitle(contactTitle(contact));
        return view;
    }

    /** 对端身份说明:指导教师 / 团队负责人 / 团队成员 */
    private String titleOf(Long peerId) {
        TeamView led = teamRepository.findByLeaderId(peerId).stream().findFirst().orElse(null);
        if (led != null) {
            return led.getName() + " 负责人";
        }
        List<TeamView> guided = teamRepository.findByTeacherId(peerId);
        if (!guided.isEmpty()) {
            return "指导教师";
        }
        if (teamMemberRepository.findTeamIdsByUser(peerId).size() > 0) {
            return "团队成员";
        }
        return null;
    }

    private String contactTitle(DirectContactRepository.Contact contact) {
        // 管理员通讯录里没有所属团队,按平台角色标注身份
        if (contact.getTeamName() == null) {
            return switch (contact.getRole() == null ? "" : contact.getRole()) {
                case "ADMIN" -> "平台管理员";
                case "TEACHER" -> "指导教师";
                case "LEADER" -> "团队负责人";
                default -> "学生";
            };
        }
        if ("TEACHER".equals(contact.getMemberRole())) {
            return contact.getTeamName() + " 指导教师";
        }
        if ("LEADER".equals(contact.getMemberRole())) {
            return contact.getTeamName() + " 负责人";
        }
        return contact.getTeamName() + " 成员";
    }

    /** 会话对端用户 id */
    private Long peerOf(DirectChatView chat, Long userId) {
        DirectChat full = directChatRepository.findById(chat.getChatId());
        if (full == null) {
            return null;
        }
        return full.getUserAId().equals(userId) ? full.getUserBId() : full.getUserAId();
    }

    /** 场景归一化:非法值一律按 OTHER 处理 */
    private String normalizeScope(String scope) {
        if (scope == null || scope.isBlank()) {
            return "OTHER";
        }
        String upper = scope.trim().toUpperCase();
        return switch (upper) {
            case "TEACHER", "ADMIN", "TEAM", "RECRUITMENT" -> upper;
            default -> "OTHER";
        };
    }

    private String realNameOf(Long userId) {
        User user = userRepository.findById(userId);
        return user == null ? "同学" : user.getRealName();
    }
}
