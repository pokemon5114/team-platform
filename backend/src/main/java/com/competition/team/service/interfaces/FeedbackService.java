package com.competition.team.service.interfaces;

import com.competition.team.dto.request.CreateFeedbackRequest;
import com.competition.team.dto.response.FeedbackView;
import com.competition.team.dto.response.TeacherWorkload;

import java.util.List;

/**
 * 指导教师反馈服务
 */
public interface FeedbackService {

    /** 教师对项目提交反馈 */
    FeedbackView create(Long teacherId, Long projectId, CreateFeedbackRequest request);

    /** 项目的反馈列表 */
    List<FeedbackView> listByProject(Long projectId);

    /** 我给出的反馈 */
    List<FeedbackView> listByTeacher(Long teacherId);

    /** 删除反馈(仅作者本人或管理员) */
    void delete(Long userId, Long feedbackId);

    /** 教师工作量统计 */
    TeacherWorkload workload(Long teacherId);
}
