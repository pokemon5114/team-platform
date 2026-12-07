package com.competition.team.dto.response;

import com.competition.team.entity.Project;
import com.competition.team.entity.enums.ProjectStatus;
import com.competition.team.entity.enums.TeamType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 项目响应 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectResponse {
    private Long id;
    private String name;
    private TeamType type;
    private Long competitionId;
    private String competitionName;
    private String description;
    private LocalDate startDate;
    private LocalDate endDate;
    private ProjectStatus status;
    private Long creatorId;
    private Long teamId;
    private String teamName;
    private LocalDateTime createTime;
    /** 风险等级:LOW / MEDIUM / HIGH */
    private String riskLevel;
    private Integer riskScore;
    private List<String> riskReasons;

    public static ProjectResponse from(Project project, String teamName, String competitionName) {
        return new ProjectResponse(project.getId(), project.getName(), project.getType(), project.getCompetitionId(),
                competitionName, project.getDescription(),
                project.getStartDate(), project.getEndDate(), project.getStatus(), project.getCreatorId(),
                project.getTeamId(), teamName, project.getCreateTime(), null, null, null);
    }

    /** 附加风险信息 */
    public ProjectResponse withRisk(ProjectRiskView risk) {
        this.riskLevel = risk.level();
        this.riskScore = risk.score();
        this.riskReasons = risk.reasons();
        return this;
    }
}
