package com.competition.team.service.interfaces;

import com.competition.team.common.PageResult;
import com.competition.team.dto.request.CreateRecruitmentRequest;
import com.competition.team.dto.request.RecruitmentQuestionRequest;
import com.competition.team.dto.request.UpdateRecruitmentRequest;
import com.competition.team.dto.response.RecruitmentDiagnostic;
import com.competition.team.dto.response.RecruitmentQuestionResponse;
import com.competition.team.dto.response.RecruitmentResponse;
import com.competition.team.entity.enums.RecruitmentStatus;

import java.util.List;

/**
 * 招募服务
 */
public interface RecruitmentService {

    RecruitmentResponse create(Long userId, CreateRecruitmentRequest request);

    PageResult<RecruitmentResponse> page(String keyword, RecruitmentStatus status, Boolean excludeClosed,
                                        Integer pageNum, Integer pageSize);

    RecruitmentResponse detail(Long recruitmentId);

    RecruitmentResponse update(Long userId, Long recruitmentId, UpdateRecruitmentRequest request);

    void close(Long userId, Long recruitmentId);

    List<RecruitmentResponse> listByTeam(Long teamId);

    List<RecruitmentResponse> findByTeamForLeader(Long userId, Long teamId);

    /** 招募诊断:申请量、转化率、候补与优化建议(仅团队负责人) */
    List<RecruitmentDiagnostic> diagnostics(Long userId, Long teamId);

    /** 岗位测评题库(仅团队负责人) */
    List<RecruitmentQuestionResponse> questions(Long userId, Long recruitmentId);

    /** 为岗位新增测评题目(仅团队负责人) */
    RecruitmentQuestionResponse addQuestion(Long userId, Long recruitmentId, RecruitmentQuestionRequest request);

    RecruitmentQuestionResponse updateQuestion(Long userId, Long recruitmentId, Long questionId,
                                               RecruitmentQuestionRequest request);

    /** 删除岗位测评题目(仅团队负责人) */
    void deleteQuestion(Long userId, Long recruitmentId, Long questionId);
}
