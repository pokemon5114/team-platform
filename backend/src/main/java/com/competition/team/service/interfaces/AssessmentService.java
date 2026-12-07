package com.competition.team.service.interfaces;

import com.competition.team.dto.response.AssessmentDetailResponse;
import com.competition.team.dto.response.AssessmentPaperResponse;
import com.competition.team.dto.response.AssessmentResultResponse;
import com.competition.team.dto.response.CandidateAnswerResponse;

import java.util.List;
import java.util.Map;

/** 能力测评:限时答题、自动判分 */
public interface AssessmentService {

    /** 开始测评(已有未过期试卷则继续使用) */
    AssessmentPaperResponse start(Long userId, Long recruitmentId);

    /** 交卷并自动判分 */
    AssessmentResultResponse submit(Long userId, Long assessmentId, Map<Long, String> answers);

    /** 我的测评记录 */
    List<AssessmentResultResponse> myAssessments(Long userId);

    /** 查看本人测评的答题详情(题目、选择、正确答案与解析) */
    AssessmentDetailResponse detail(Long userId, Long assessmentId);

    /** 某用户在指定岗位的最新测评分,未测评返回 null */
    Double scoreFor(Long userId, Long recruitmentId);

    /** 某用户所有已提交测评中的最高分,未测评返回 null */
    Double maxScore(Long userId);

    /** 团队负责人查看候选人在某岗位的文字/开放题作答 */
    List<CandidateAnswerResponse> candidateTextAnswers(Long leaderId, Long recruitmentId, Long candidateId);
}
