package com.competition.team.service.interfaces;

import com.competition.team.dto.request.TeamChatSendRequest;
import com.competition.team.dto.response.TeamChatMessageView;

import java.util.List;

/** 项目团队群聊 */
public interface TeamChatService {

    List<TeamChatMessageView> list(Long userId, Long projectId);

    TeamChatMessageView send(Long userId, Long projectId, TeamChatSendRequest request);
}
