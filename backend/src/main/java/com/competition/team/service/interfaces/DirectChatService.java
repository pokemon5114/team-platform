package com.competition.team.service.interfaces;

import com.competition.team.dto.request.DirectChatSendRequest;
import com.competition.team.dto.response.DirectChatMessageView;
import com.competition.team.dto.response.DirectChatView;
import com.competition.team.dto.response.DirectContactView;

import java.util.List;

/**
 * 私聊服务:任意两名用户之间的一对一沟通。
 *
 * <p>与招募岗位会话(recruitment_chat)并行存在,互不影响:
 * 本服务用于教师/管理员与团队负责人、团队成员之间的沟通,
 * 也用于项目群聊中点击对方姓名发起的私聊。
 */
public interface DirectChatService {

    /** 我的私聊会话列表 */
    List<DirectChatView> myChats(Long userId);

    /** 打开(或创建)与某个用户的私聊 */
    Long open(Long userId, Long peerId, String scope);

    /** 会话消息(按时间正序) */
    List<DirectChatMessageView> messages(Long userId, Long chatId);

    /** 发送消息 */
    DirectChatMessageView send(Long userId, Long chatId, DirectChatSendRequest request);

    /** 校验当前用户是否为会话参与方,返回对端用户 id */
    Long requireParticipant(Long userId, Long chatId);

    /**
     * 可私聊联系人。
     *
     * <p>教师与管理员能看到全部团队负责人与成员,
     * 学生与负责人只能看到自己所在团队的成员。
     */
    List<DirectContactView> contacts(Long userId, String keyword);
}
