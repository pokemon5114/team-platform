package com.competition.team.service.interfaces;

import com.competition.team.common.PageResult;
import com.competition.team.dto.request.CreateAchievementRequest;
import com.competition.team.dto.response.AchievementView;
import com.competition.team.entity.enums.AchievementStatus;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/**
 * 成果管理服务
 */
public interface AchievementService {

    /** 新建成果(可先只登记信息,再上传附件) */
    AchievementView create(Long userId, CreateAchievementRequest request);

    /** 上传/替换成果附件 */
    AchievementView uploadFile(Long userId, Long achievementId, MultipartFile file);

    /** 上传/替换成果附件(原始字节) */
    AchievementView uploadFile(Long userId, Long achievementId, String fileName, byte[] content);

    /** 成果列表(可按项目、审核状态过滤) */
    PageResult<AchievementView> page(Long projectId, AchievementStatus status, Integer pageNum, Integer pageSize);

    /** 学生视角:本人上传、所在团队或本人创建项目的成果 */
    PageResult<AchievementView> pageForMember(Long userId, Long projectId, AchievementStatus status,
                                              Integer pageNum, Integer pageSize);

    /** 教师视角:所绑定团队提交的成果 */
    PageResult<AchievementView> pageForTeacher(Long teacherId, Long projectId, AchievementStatus status,
                                               Integer pageNum, Integer pageSize);

    /** 审核成果(教师/管理员) */
    AchievementView review(Long reviewerId, Long achievementId, boolean approved, String note);

    /** 我上传的成果 */
    PageResult<AchievementView> mine(Long userId, Integer pageNum, Integer pageSize);

    /** 成果详情 */
    AchievementView detail(Long achievementId);

    /** 下载附件 */
    Resource download(Long achievementId);

    /** 删除成果 */
    void delete(Long userId, Long achievementId);
}
