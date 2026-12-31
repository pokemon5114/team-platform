package com.competition.team.dto.response;

import lombok.Data;

/**
 * 可私聊联系人视图。
 *
 * <p>用于教师/管理员在沟通面板里找到团队负责人与团队成员,
 * 学生/负责人则看到自己所在团队的成员。
 */
@Data
public class DirectContactView {
    private Long userId;
    private String realName;
    /** 平台角色:STUDENT / LEADER / TEACHER / ADMIN */
    private String role;
    private String college;
    private Long teamId;
    private String teamName;
    /** 团队内角色:LEADER 负责人 / MEMBER 成员 */
    private String memberRole;
    /** 身份说明,如「XX 团队负责人」 */
    private String title;
}
