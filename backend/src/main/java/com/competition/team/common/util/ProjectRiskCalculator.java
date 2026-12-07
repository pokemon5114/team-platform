package com.competition.team.common.util;

import com.competition.team.dto.response.ProjectRiskView;
import com.competition.team.dto.response.TaskView;
import com.competition.team.entity.Milestone;
import com.competition.team.entity.Project;
import com.competition.team.entity.enums.MilestoneStatus;
import com.competition.team.entity.enums.ProjectStatus;
import com.competition.team.entity.enums.TaskStatus;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * 项目风险计算:基于任务、里程碑与项目计划日期推导风险等级,不依赖额外数据表。
 * <p>HIGH: 逾期任务≥2、项目已过结束日期、或存在逾期里程碑;</p>
 * <p>MEDIUM: 逾期任务=1、3 天内到期任务、或临期且完成率不足 60%;</p>
 * <p>LOW: 其余情况。</p>
 */
public final class ProjectRiskCalculator {

    private ProjectRiskCalculator() {
    }

    public static ProjectRiskView evaluate(Project project, List<TaskView> tasks, List<Milestone> milestones) {
        if (project == null || project.getStatus() == ProjectStatus.COMPLETED) {
            return ProjectRiskView.low();
        }
        LocalDate today = LocalDate.now();
        List<TaskView> safeTasks = tasks == null ? List.of() : tasks;
        List<Milestone> safeMilestones = milestones == null ? List.of() : milestones;
        List<String> reasons = new ArrayList<>();
        int score = 0;

        long overdueTasks = safeTasks.stream()
                .filter(t -> t.getStatus() != TaskStatus.DONE)
                .filter(t -> t.getDeadline() != null && t.getDeadline().toLocalDate().isBefore(today))
                .count();
        long dueSoonTasks = safeTasks.stream()
                .filter(t -> t.getStatus() != TaskStatus.DONE)
                .filter(t -> t.getDeadline() != null
                        && !t.getDeadline().toLocalDate().isBefore(today)
                        && !t.getDeadline().toLocalDate().isAfter(today.plusDays(3)))
                .count();
        long overdueMilestones = safeMilestones.stream()
                .filter(m -> m.getStatus() != MilestoneStatus.COMPLETED)
                .filter(m -> m.getDeadline() != null && m.getDeadline().toLocalDate().isBefore(today))
                .count();

        int total = safeTasks.size();
        int done = (int) safeTasks.stream().filter(t -> t.getStatus() == TaskStatus.DONE).count();
        int rate = total == 0 ? 0 : (int) Math.round(done * 100.0 / total);

        boolean pastEnd = project.getEndDate() != null && project.getEndDate().isBefore(today);
        if (pastEnd) {
            score += 45;
            reasons.add("项目已超过计划结束日期(" + project.getEndDate() + ")");
        }
        if (overdueTasks >= 2) {
            score += 30;
            reasons.add(overdueTasks + " 个任务已逾期未完成");
        } else if (overdueTasks == 1) {
            score += 18;
            reasons.add("1 个任务已逾期未完成");
        }
        if (overdueMilestones > 0) {
            score += 20;
            reasons.add(overdueMilestones + " 个里程碑已逾期未完成");
        }
        if (dueSoonTasks > 0) {
            score += 10;
            reasons.add(dueSoonTasks + " 个任务将在 3 天内到期");
        }
        if (project.getEndDate() != null) {
            long daysLeft = ChronoUnit.DAYS.between(today, project.getEndDate());
            if (daysLeft >= 0 && daysLeft <= 7 && total > 0 && rate < 60) {
                score += 15;
                reasons.add("距计划结束仅剩 " + daysLeft + " 天,任务完成率 " + rate + "%");
            }
        }

        score = Math.min(score, 100);
        String level = score >= 50 ? "HIGH" : (score >= 25 ? "MEDIUM" : "LOW");
        return new ProjectRiskView(level, score, List.copyOf(reasons));
    }
}
