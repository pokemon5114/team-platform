package com.competition.team.service;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.request.*;
import com.competition.team.dto.response.ApplicationView;
import com.competition.team.dto.response.LoginResponse;
import com.competition.team.dto.response.RecruitmentResponse;
import com.competition.team.dto.response.TeamView;
import com.competition.team.service.interfaces.ApplicationService;
import com.competition.team.service.interfaces.RecruitmentService;
import com.competition.team.service.interfaces.TeamService;
import com.competition.team.service.interfaces.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class TeamRecruitmentFlowTest {

    @Autowired
    private UserService userService;
    @Autowired
    private TeamService teamService;
    @Autowired
    private RecruitmentService recruitmentService;
    @Autowired
    private ApplicationService applicationService;

    @Test
    void 学生申请入队_负责人审核通过_加入团队() {
        // student001 创建团队并发布招募
        Long leaderId = userService.login(new LoginRequest("student001", "student123")).user().id();
        TeamView team = teamService.create(leaderId, new CreateTeamRequest(
                "测试团队-流程验证", "CUSTOM", null, 3, "流程测试"));
        RecruitmentResponse recruitment = recruitmentService.create(leaderId,
                new CreateRecruitmentRequest(team.getId(), null, "后端开发",
                        List.of("Vue.js"), "负责后端开发", 2, "OPTIONAL", null));

        // student002 申请
        Long applicantId = userService.login(new LoginRequest("student002", "student123")).user().id();
        ApplicationView application = applicationService.submit(applicantId,
                new ApplicationRequest(recruitment.getId(), "熟悉 Java 开发", null, null, null));
        assertEquals("PENDING", application.getStatus().name());

        // 负责人审核通过
        ApplicationView reviewed = applicationService.review(leaderId, application.getId(),
                new ReviewRequest(true, null));
        assertEquals("APPROVED", reviewed.getStatus().name());

        // 申请者已成为团队成员
        assertTrue(teamService.myJoined(applicantId).stream()
                .anyMatch(t -> t.getId().equals(team.getId())));
    }

    @Test
    void 重复申请_返回冲突() {
        Long leaderId = userService.login(new LoginRequest("student001", "student123")).user().id();
        TeamView team = teamService.create(leaderId, new CreateTeamRequest(
                "测试团队-重复申请", "CUSTOM", null, 3, null));
        RecruitmentResponse recruitment = recruitmentService.create(leaderId,
                new CreateRecruitmentRequest(team.getId(), null, "前端开发", null, null, 1, "OPTIONAL", null));

        Long applicantId = userService.login(new LoginRequest("student003", "student123")).user().id();
        applicationService.submit(applicantId, new ApplicationRequest(recruitment.getId(), "第一次申请", null, null, null));

        BusinessException e = assertThrows(BusinessException.class,
                () -> applicationService.submit(applicantId, new ApplicationRequest(recruitment.getId(), "第二次申请", null, null, null)));
        assertEquals(ErrorCode.CONFLICT.getCode(), e.getErrorCode().getCode());
    }

    @Test
    void 非负责人无法审核() {
        Long leaderId = userService.login(new LoginRequest("student001", "student123")).user().id();
        TeamView team = teamService.create(leaderId, new CreateTeamRequest(
                "测试团队-权限", "CUSTOM", null, 3, null));
        RecruitmentResponse recruitment = recruitmentService.create(leaderId,
                new CreateRecruitmentRequest(team.getId(), null, "测试岗", null, null, 1, "OPTIONAL", null));

        Long applicantId = userService.login(new LoginRequest("student002", "student123")).user().id();
        ApplicationView application = applicationService.submit(applicantId,
                new ApplicationRequest(recruitment.getId(), "申请说明", null, null, null));

        Long strangerId = userService.login(new LoginRequest("student003", "student123")).user().id();
        BusinessException e = assertThrows(BusinessException.class,
                () -> applicationService.review(strangerId, application.getId(), new ReviewRequest(true, null)));
        assertEquals(ErrorCode.FORBIDDEN.getCode(), e.getErrorCode().getCode());
    }
}
