package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 指导教师反馈 */
@Data
public class TeacherFeedback {
    private Long id;
    private Long projectId;
    private Long teacherId;
    /** 评分 1~5 */
    private Integer score;
    /** 评价内容 */
    private String content;
    /** 改进建议 */
    private String suggestion;
    private LocalDateTime createTime;
}
