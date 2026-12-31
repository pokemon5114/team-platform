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


    /** 岗位开放申请前必须配置测评题(报告:负责人需为岗位准备测评题) */
    private void addQuestion(Long leaderId, Long recruitmentId) {
        recruitmentService.addQuestion(leaderId, recruitmentId,
                new RecruitmentQuestionRequest("CHOICE", "该岗位最需要的能力是?", "编码", "沟通", "设计", "测试", "A", 1, "流程测试题"));
    }

    /** 注册一个全新申请人:演示数据中已有学生在队,新注册账号不受同时在队上限影响 */
    private Long registerApplicant(String username, String college) {
        userService.register(new RegisterRequest(username, "student123", username, "T" + username,
                college, 3, username + "@test.edu", null));
        return userService.login(new LoginRequest(username, "student123")).user().id();
    }

    /** 补齐能力档案(完整度需 ≥60%):简介/项目经历/获奖经历/每周投入时间/技能标签 */
    private void completeProfile(Long userId, String... tagNames) {
        userService.updateProfile(userId, new AbilityProfileRequest(
                "热爱技术与协作,希望加入项目组", "参与过校园项目开发", "校级竞赛三等奖", 15));
        for (String name : tagNames) {
            userService.addTag(userId, new SkillTagRequest(null, name, "技术"));
        }
    }

    @Test
    void 学生申请入队_负责人审核通过_加入团队() {
        // student001 创建团队并发布招募
        Long leaderId = userService.login(new LoginRequest("student001", "student123")).user().id();
        TeamView team = teamService.create(leaderId, new CreateTeamRequest(
                "测试团队-流程验证", "CUSTOM", null, 3, "流程测试"));
        RecruitmentResponse recruitment = recruitmentService.create(leaderId,
                new CreateRecruitmentRequest(team.getId(), null, "后端开发",
                        List.of("Vue.js"), "负责后端开发", 2, "OPTIONAL", null));
        addQuestion(leaderId, recruitment.getId());

        // student002 申请
        Long applicantId = registerApplicant("applicant001", "计算机学院");
        completeProfile(applicantId, "Vue.js", "Java");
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
        addQuestion(leaderId, recruitment.getId());

        Long applicantId = registerApplicant("applicant002", "计算机学院");
        completeProfile(applicantId, "Java", "Python");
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
        addQuestion(leaderId, recruitment.getId());

        Long applicantId = registerApplicant("applicant003", "计算机学院");
        completeProfile(applicantId, "Java", "Python");
        ApplicationView application = applicationService.submit(applicantId,
                new ApplicationRequest(recruitment.getId(), "申请说明", null, null, null));

        Long strangerId = registerApplicant("applicant004", "软件学院");
        BusinessException e = assertThrows(BusinessException.class,
                () -> applicationService.review(strangerId, application.getId(), new ReviewRequest(true, null)));
        assertEquals(ErrorCode.FORBIDDEN.getCode(), e.getErrorCode().getCode());
    }
}
