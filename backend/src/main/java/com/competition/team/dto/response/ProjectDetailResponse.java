package com.competition.team.dto.response;

import com.competition.team.entity.Milestone;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/** 项目详情响应:基本信息 + 里程碑 + 任务 */
@Data
@AllArgsConstructor
public class ProjectDetailResponse {
    private ProjectResponse project;
    private List<Milestone> milestones;
    private List<TaskView> tasks;
}
