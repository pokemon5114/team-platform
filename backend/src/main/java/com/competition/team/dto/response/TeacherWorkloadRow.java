package com.competition.team.dto.response;

import lombok.Data;

/** 教师指导工作量行 */
@Data
public class TeacherWorkloadRow {
    private String name;
    private long teams;
    private long projects;
    private long feedbacks;
    private long reviews;
}
