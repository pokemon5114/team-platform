package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.request.RecruitmentChatSendRequest;
import com.competition.team.dto.response.RecruitmentChatMessageView;
import com.competition.team.dto.response.RecruitmentChatView;
import com.competition.team.entity.Recruitment;
import com.competition.team.entity.RecruitmentChat;
import com.competition.team.entity.RecruitmentChatMessage;
import com.competition.team.entity.Team;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.UserRole;
import com.competition.team.repository.RecruitmentChatRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.RecruitmentChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 候选人沟通:学生与团队负责人围绕某个招募岗位的直接沟通
 */
@Service
@RequiredArgsConstructor
public class RecruitmentChatServiceImpl implements RecruitmentChatService {

    /** 单会话最多回看多少条消息 */
    private static final int RECENT_LIMIT = 100;

    private final RecruitmentChatRepository recruitmentChatRepository;
    private final RecruitmentRepository recruitmentRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;

    @Override
    public List<RecruitmentChatView> myChats(Long userId) {
        List<RecruitmentChatView> chats = recruitmentChatRepository.findChatsByUser(userId);
        for (RecruitmentChatView chat : chats) {
            // 对端:学生侧看到的是队长,队长侧看到的是候选人
            Long peerId = chat.getStudentId().equals(userId) ? chat.getLeaderId() : chat.getStudentId();
            chat.setPeerId(peerId);
            chat.setPeerName(realNameOf(peerId));
        }
        return chats;
    }

    @Override
    @Transactional
    public Long open(Long userId, Long recruitmentId) {
        Recruitment recruitment = recruitmentRepository.findById(recruitmentId);
        if (recruitment == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "招募岗位不存在");
        }
        Team team = teamRepository.findById(recruitment.getTeamId());
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (team.getLeaderId().equals(userId)) {
            // 负责人侧:候选人会话在收到学生消息时自动建立,这里直接返回已有会话
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "负责人请从候选人列表中选择候选人发起沟通");
        }
        User user = userRepository.findById(userId);
        if (user == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "用户不存在");
        }
        if (user.getRole() != UserRole.STUDENT && user.getRole() != UserRole.LEADER) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅学生可与团队负责人沟通");
        }
        RecruitmentChat chat = recruitmentChatRepository.findByRecruitmentAndStudent(recruitmentId, userId);
        if (chat != null) {
            return chat.getId();
        }
        RecruitmentChat created = new RecruitmentChat();
        created.setRecruitmentId(recruitmentId);
        created.setTeamId(team.getId());
        created.setStudentId(userId);
        created.setLeaderId(team.getLeaderId());
        created.setLastMessage("会话已建立");
        recruitmentChatRepository.insert(created);
        return created.getId();
    }

    @Override
    @Transactional
    public Long openWithCandidate(Long leaderId, Long recruitmentId, Long studentId) {
        Recruitment recruitment = recruitmentRepository.findById(recruitmentId);
        if (recruitment == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "招募岗位不存在");
        }
        Team team = teamRepository.findById(recruitment.getTeamId());
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (!team.getLeaderId().equals(leaderId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队负责人可发起候选人沟通");
        }
        if (studentId == null || studentId.equals(leaderId)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "请选择要沟通的候选人");
        }
        if (userRepository.findById(studentId) == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "候选人不存在");
        }
        RecruitmentChat chat = recruitmentChatRepository.findByRecruitmentAndStudent(recruitmentId, studentId);
        if (chat != null) {
            return chat.getId();
        }
        RecruitmentChat created = new RecruitmentChat();
        created.setRecruitmentId(recruitmentId);
        created.setTeamId(team.getId());
        created.setStudentId(studentId);
        created.setLeaderId(leaderId);
        created.setLastMessage("会话已建立");
        recruitmentChatRepository.insert(created);
        return created.getId();
    }

    @Override
    public List<RecruitmentChatMessageView> messages(Long userId, Long chatId) {
        requireMember(userId, chatId);
        List<RecruitmentChatMessageView> messages =
                new ArrayList<>(recruitmentChatRepository.findRecentMessages(chatId, RECENT_LIMIT));
        // 仓储按 id 倒序返回,界面按时间正序展示
        java.util.Collections.reverse(messages);
        recruitmentChatRepository.markReadByPeer(chatId, userId);
        return messages;
    }

    @Override
    @Transactional
    public RecruitmentChatMessageView send(Long userId, Long chatId, RecruitmentChatSendRequest request) {
        RecruitmentChat chat = requireMember(userId, chatId);
        String content = request.content() == null ? "" : request.content().trim();
        if (content.isEmpty()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "消息内容不能为空");
        }
        RecruitmentChatMessage message = new RecruitmentChatMessage();
        message.setChatId(chatId);
        message.setSenderId(userId);
        message.setContent(content);
        recruitmentChatRepository.insertMessage(message);
        recruitmentChatRepository.touch(chatId, content);

        RecruitmentChatMessageView view = new RecruitmentChatMessageView();
        view.setId(message.getId());
        view.setChatId(chatId);
        view.setSenderId(userId);
        view.setSenderName(realNameOf(userId));
        view.setContent(content);
        view.setIsRead(Boolean.TRUE);
        view.setCreateTime(LocalDateTime.now());
        // 供实时推送使用
        view.setPeerId(chat.getStudentId().equals(userId) ? chat.getLeaderId() : chat.getStudentId());
        return view;
    }

    /** 校验当前用户是该会话的参与方(学生或负责人) */
    private RecruitmentChat requireMember(Long userId, Long chatId) {
        RecruitmentChat chat = recruitmentChatRepository.findById(chatId);
        if (chat == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "会话不存在");
        }
        if (!chat.getStudentId().equals(userId) && !chat.getLeaderId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "无权查看该会话");
        }
        return chat;
    }

    private String realNameOf(Long userId) {
        User user = userRepository.findById(userId);
        return user == null ? "同学" : user.getRealName();
    }
}
