package com.competition.team.service;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.dto.request.CreateRecruitmentRequest;
import com.competition.team.dto.request.CreateTeamRequest;
import com.competition.team.dto.request.LoginRequest;
import com.competition.team.dto.request.RecruitmentChatSendRequest;
import com.competition.team.dto.request.RegisterRequest;
import com.competition.team.dto.response.RecruitmentChatMessageView;
import com.competition.team.dto.response.RecruitmentChatView;
import com.competition.team.dto.response.RecruitmentResponse;
import com.competition.team.dto.response.TeamView;
import com.competition.team.service.interfaces.RecruitmentChatService;
import com.competition.team.service.interfaces.RecruitmentService;
import com.competition.team.service.interfaces.TeamService;
import com.competition.team.service.interfaces.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 候选人沟通(学生 ↔ 团队负责人)流程测试
 */
@SpringBootTest
@Transactional
class RecruitmentChatFlowTest {

    @Autowired
    private UserService userService;
    @Autowired
    private TeamService teamService;
    @Autowired
    private RecruitmentService recruitmentService;
    @Autowired
    private RecruitmentChatService recruitmentChatService;

    private Long registerApplicant(String username) {
        userService.register(new RegisterRequest(username, "student123", username, "T" + username,
                "计算机学院", 3, username + "@test.edu", null));
        return userService.login(new LoginRequest(username, "student123")).user().id();
    }

    @Test
    void 学生与负责人双向沟通_消息互通且对端正确() {
        // 负责人建团队并发布岗位
        Long leaderId = userService.login(new LoginRequest("student001", "student123")).user().id();
        TeamView team = teamService.create(leaderId, new CreateTeamRequest(
                "测试团队-候选人沟通", "CUSTOM", null, 3, "沟通流程测试"));
        RecruitmentResponse recruitment = recruitmentService.create(leaderId,
                new CreateRecruitmentRequest(team.getId(), null, "前端开发",
                        List.of("Vue.js"), "负责前端开发", 2, "OPTIONAL", null));

        Long studentId = registerApplicant("chatstudent001");

        // 学生侧:发起沟通,自动建立会话
        Long chatId = recruitmentChatService.open(studentId, recruitment.getId());
        assertNotNull(chatId);

        // 重复发起应复用同一会话
        assertEquals(chatId, recruitmentChatService.open(studentId, recruitment.getId()));

        // 负责人侧:能看到该会话,并能看到对端是学生
        List<RecruitmentChatView> leaderChats = recruitmentChatService.myChats(leaderId);
        assertEquals(1, leaderChats.size());
        assertEquals(chatId, leaderChats.get(0).getChatId());
        assertEquals(studentId, leaderChats.get(0).getPeerId());
        assertEquals("前端开发", leaderChats.get(0).getPositionName());

        // 学生侧看到的是负责人
        List<RecruitmentChatView> studentChats = recruitmentChatService.myChats(studentId);
        assertEquals(1, studentChats.size());
        assertEquals(leaderId, studentChats.get(0).getPeerId());

        // 学生发消息,负责人能收到
        RecruitmentChatMessageView sent = recruitmentChatService.send(studentId, chatId,
                new RecruitmentChatSendRequest("你好,我想加入这个团队"));
        assertEquals(studentId, sent.getSenderId());
        assertEquals(leaderId, sent.getPeerId(), "推送对象应是对方");

        List<RecruitmentChatMessageView> leaderMessages = recruitmentChatService.messages(leaderId, chatId);
        assertEquals(1, leaderMessages.size());
        assertEquals("你好,我想加入这个团队", leaderMessages.get(0).getContent());

        // 负责人回复,学生能收到,且按时间正序
        recruitmentChatService.send(leaderId, chatId, new RecruitmentChatSendRequest("欢迎,来聊聊"));
        List<RecruitmentChatMessageView> studentMessages = recruitmentChatService.messages(studentId, chatId);
        assertEquals(2, studentMessages.size());
        assertEquals("你好,我想加入这个团队", studentMessages.get(0).getContent());
        assertEquals("欢迎,来聊聊", studentMessages.get(1).getContent());

        // 消息列表里的会话摘要:最后一条消息与未读数
        List<RecruitmentChatView> refreshed = recruitmentChatService.myChats(studentId);
        assertEquals("欢迎,来聊聊", refreshed.get(0).getLastMessage());
    }

    @Test
    void 负责人不能通过学生入口发起会话() {
        Long leaderId = userService.login(new LoginRequest("student001", "student123")).user().id();
        TeamView team = teamService.create(leaderId, new CreateTeamRequest(
                "测试团队-负责人入口", "CUSTOM", null, 3, "入口校验测试"));
        RecruitmentResponse recruitment = recruitmentService.create(leaderId,
                new CreateRecruitmentRequest(team.getId(), null, "后端开发",
                        List.of("Java"), "负责后端开发", 1, "OPTIONAL", null));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> recruitmentChatService.open(leaderId, recruitment.getId()));
        assertTrue(ex.getMessage().contains("候选人"), "应提示负责人从候选人列表发起沟通");
    }

    @Test
    void 非会话参与方无法读取或发送消息() {
        Long leaderId = userService.login(new LoginRequest("student001", "student123")).user().id();
        TeamView team = teamService.create(leaderId, new CreateTeamRequest(
                "测试团队-越权校验", "CUSTOM", null, 3, "权限校验测试"));
        RecruitmentResponse recruitment = recruitmentService.create(leaderId,
                new CreateRecruitmentRequest(team.getId(), null, "测试岗",
                        List.of("Java"), "负责测试", 1, "OPTIONAL", null));

        Long studentId = registerApplicant("chatstudent002");
        Long chatId = recruitmentChatService.open(studentId, recruitment.getId());

        Long outsider = registerApplicant("chatoutsider001");
        assertThrows(BusinessException.class, () -> recruitmentChatService.messages(outsider, chatId));
        assertThrows(BusinessException.class, () -> recruitmentChatService.send(outsider, chatId,
                new RecruitmentChatSendRequest("偷偷看看")));
    }

    @Test
    void 负责人为候选人发起会话_可复用已有会话() {
        Long leaderId = userService.login(new LoginRequest("student001", "student123")).user().id();
        TeamView team = teamService.create(leaderId, new CreateTeamRequest(
                "测试团队-负责人主动", "CUSTOM", null, 3, "主动沟通测试"));
        RecruitmentResponse recruitment = recruitmentService.create(leaderId,
                new CreateRecruitmentRequest(team.getId(), null, "算法岗",
                        List.of("Python"), "负责算法", 1, "OPTIONAL", null));

        Long studentId = registerApplicant("chatstudent003");

        Long chatId = recruitmentChatService.openWithCandidate(leaderId, recruitment.getId(), studentId);
        assertNotNull(chatId);
        // 再次发起应复用
        assertEquals(chatId, recruitmentChatService.openWithCandidate(leaderId, recruitment.getId(), studentId));

        // 非负责人不能替候选人建会话
        Long otherLeader = registerApplicant("chatleader001");
        assertThrows(BusinessException.class,
                () -> recruitmentChatService.openWithCandidate(otherLeader, recruitment.getId(), studentId));
    }
}
