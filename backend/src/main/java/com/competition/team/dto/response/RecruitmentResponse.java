package com.competition.team.dto.response;

import com.competition.team.common.util.JsonUtils;
import com.competition.team.entity.enums.RecruitmentStatus;
import com.competition.team.entity.enums.TeamStatus;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 招募响应(技能要求解析为数组) */
@Data
public class RecruitmentResponse {
    private Long id;
    private Long teamId;
    private String teamName;
    private TeamStatus teamStatus;
    private Long competitionId;
    private String competitionName;
    private String positionName;
    private List<String> skillRequirements;
    private String jobDescription;
    private Integer neededNumber;
    /** 测评门槛: REQUIRED 必测 / OPTIONAL 选测 / AFTER_APPLY 先申请后测 */
    private String assessmentMode;
    /** 待处理申请数(待审核 + 候补) */
    private Integer currentNumber;
    /** 已录用人数 */
    private Integer approvedNumber;
    /** 候补人数 */
    private Integer waitlistNumber;
    /** 剩余名额 */
    private Integer remainingNumber;
    private RecruitmentStatus status;
    private LocalDateTime publishTime;
    private LocalDateTime deadline;
    /** 该岗位已配置的测评题目数,为 0 时学生不能申请 */
    private Integer questionCount = 0;

    public static RecruitmentResponse from(RecruitmentView view) {
        RecruitmentResponse response = new RecruitmentResponse();
        response.setId(view.getId());
        response.setTeamId(view.getTeamId());
        response.setTeamName(view.getTeamName());
        response.setTeamStatus(view.getTeamStatus());
        response.setCompetitionId(view.getCompetitionId());
        response.setCompetitionName(view.getCompetitionName());
        response.setPositionName(view.getPositionName());
        response.setSkillRequirements(JsonUtils.parseList(view.getSkillRequirements()));
        response.setJobDescription(view.getJobDescription());
        response.setNeededNumber(view.getNeededNumber());
        response.setAssessmentMode(view.getAssessmentMode() == null ? "REQUIRED" : view.getAssessmentMode());
        response.setCurrentNumber(view.getCurrentNumber());
        response.setApprovedNumber(view.getApprovedNumber());
        response.setWaitlistNumber(view.getWaitlistNumber());
        int needed = view.getNeededNumber() == null ? 0 : view.getNeededNumber();
        int approved = view.getApprovedNumber() == null ? 0 : view.getApprovedNumber();
        response.setRemainingNumber(Math.max(0, needed - approved));
        response.setStatus(view.getStatus());
        response.setPublishTime(view.getPublishTime());
        response.setDeadline(view.getDeadline());
        response.setQuestionCount(view.getQuestionCount() == null ? 0 : view.getQuestionCount());
        return response;
    }
}
