package com.competition.team.service.interfaces;

import com.competition.team.dto.request.RecruitmentChatSendRequest;
import com.competition.team.dto.response.RecruitmentChatMessageView;
import com.competition.team.dto.response.RecruitmentChatView;

import java.util.List;

/**
 * 候选人沟通服务:学生与团队负责人围绕招募岗位的沟通
 */
public interface RecruitmentChatService {

    /** 我的会话列表(学生侧与队长侧共用) */
    List<RecruitmentChatView> myChats(Long userId);

    /** 打开与某岗位的会话(不存在则创建),返回会话 id */
    Long open(Long userId, Long recruitmentId);

    /** 负责人为某个候选人建立会话,返回会话 id */
    Long openWithCandidate(Long leaderId, Long recruitmentId, Long studentId);

    /** 会话内的消息(倒序返回,最新在前) */
    List<RecruitmentChatMessageView> messages(Long userId, Long chatId);

    /** 发送消息 */
    RecruitmentChatMessageView send(Long userId, Long chatId, RecruitmentChatSendRequest request);
}
