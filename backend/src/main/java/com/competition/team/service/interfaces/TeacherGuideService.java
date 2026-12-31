package com.competition.team.service.interfaces;

import com.competition.team.dto.response.TeacherGuideView;

import java.util.List;

/**
 * 指导教师发现服务:帮助团队负责人挑选合适的指导教师。
 *
 * <p>负责人需要「找到指导老师」这一入口,本服务把平台上的教师
 * 按与本团队需求的契合度排序,并给出可解释的匹配理由。
 */
public interface TeacherGuideService {

    /**
     * 为某个团队推荐可邀请的指导教师。
     *
     * @param userId  当前用户(须为该团队负责人)
     * @param teamId  团队 id
     * @param keyword 教师姓名/学院关键字,可为空
     */
    List<TeacherGuideView> recommend(Long userId, Long teamId, String keyword);
}
