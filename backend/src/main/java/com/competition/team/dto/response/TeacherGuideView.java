package com.competition.team.dto.response;

import lombok.Data;

import java.util.List;

/**
 * 指导教师发现视图:负责人挑指导老师时使用的候选列表。
 *
 * <p>与匹配算法的思路一致,给出「方向契合度」等可解释的匹配理由,
 * 让负责人知道哪位老师更可能指导本团队。
 */
@Data
public class TeacherGuideView {
    private Long teacherId;
    private String realName;
    private String college;
    private String email;
    private String phone;
    /** 已指导的团队数 */
    private Integer guidedTeamCount;
    /** 当前指导的团队名(最多展示几个) */
    private List<String> guidedTeamNames;
    /** 本团队的需求技能与该教师指导过的团队需求的命中标签 */
    private List<String> matchedTags;
    /** 尚不具备的方向标签 */
    private List<String> missingTags;
    /** 方向契合度 0-100 */
    private Integer directionScore;
    /** 是否已是本团队指导教师 */
    private Boolean bound;
    /** 是否已发出待处理的邀请 */
    private Boolean invited;
    /** 可否继续邀请(指导教师不作为学生指导教师) */
    private Boolean available;
    /** 匹配理由说明 */
    private String reason;
}
