package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/** 教师反馈视图 */
@Data
public class FeedbackView {
    private Long id;
    private Long projectId;
    private String projectName;
    private String teamName;
    private Long teacherId;
    private String teacherName;
    private Integer score;
    private String content;
    private String suggestion;
    private LocalDateTime createTime;
}
