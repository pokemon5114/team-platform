package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.request.TeamChatSendRequest;
import com.competition.team.dto.response.TeamChatMessageView;
import com.competition.team.entity.Project;
import com.competition.team.entity.TeamChatMessage;
import com.competition.team.entity.User;
import com.competition.team.repository.ProjectRepository;
import com.competition.team.repository.TeamChatRepository;
import com.competition.team.repository.TeamMemberRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.TeamChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TeamChatServiceImpl implements TeamChatService {

    private static final int RECENT_LIMIT = 100;

    private final TeamChatRepository teamChatRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;

    @Override
    public List<TeamChatMessageView> list(Long userId, Long projectId) {
        Project project = requireMemberProject(userId, projectId);
        List<TeamChatMessageView> messages =
                new ArrayList<>(teamChatRepository.findRecent(project.getTeamId(), RECENT_LIMIT));
        java.util.Collections.reverse(messages);
        return messages;
    }

    @Override
    public TeamChatMessageView send(Long userId, Long projectId, TeamChatSendRequest request) {
        Project project = requireMemberProject(userId, projectId);
        String content = request.content().trim();
        if (content.isEmpty()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "消息内容不能为空");
        }
        TeamChatMessage message = new TeamChatMessage();
        message.setTeamId(project.getTeamId());
        message.setUserId(userId);
        message.setContent(content);
        teamChatRepository.insert(message);

        User user = userRepository.findById(userId);
        return new TeamChatMessageView(message.getId(), project.getTeamId(), userId,
                user == null ? "成员" : user.getRealName(), content, LocalDateTime.now());
    }

    /** 校验项目存在且当前用户属于项目关联团队 */
    private Project requireMemberProject(Long userId, Long projectId) {
        Project project = projectRepository.findById(projectId);
        if (project == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "项目不存在");
        }
        if (project.getTeamId() == null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该项目未关联团队,暂无团队群聊");
        }
        if (teamMemberRepository.findByTeamAndUser(project.getTeamId(), userId) == null) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队成员可使用项目群聊");
        }
        return project;
    }
}
