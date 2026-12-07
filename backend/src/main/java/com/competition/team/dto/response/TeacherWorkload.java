package com.competition.team.dto.response;

import lombok.Data;

/** 指导教师工作量统计 */
@Data
public class TeacherWorkload {
    /** 指导团队数 */
    private long guidedTeamCount;
    /** 指导团队下的项目数 */
    private long guidedProjectCount;
    /** 已给出的项目反馈数 */
    private long feedbackCount;
    /** 已审核的成果数 */
    private long reviewedAchievementCount;
}
