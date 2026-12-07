package com.competition.team.entity;

import lombok.Data;

/** 技能测评题库(单选题) */
@Data
public class SkillQuestion {
    private Long id;
    private Long tagId;
    /** 所属招募岗位;为空表示平台公共题库 */
    private Long recruitmentId;
    /** CHOICE=单项选择, TEXT=文字/开放题 */
    private String questionType;
    private String question;
    private String optionA;
    private String optionB;
    private String optionC;
    private String optionD;
    private String correctOption;
    private Integer difficulty;
    private String explanation;
}
