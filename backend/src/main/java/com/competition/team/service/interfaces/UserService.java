package com.competition.team.service.interfaces;

import com.competition.team.dto.request.*;
import com.competition.team.dto.response.*;

/**
 * 用户服务
 */
public interface UserService {

    UserResponse register(RegisterRequest request);

    LoginResponse login(LoginRequest request);

    UserResponse getCurrentUser(Long userId);

    UserResponse getUserDetail(Long userId);

    UserResponse updateMe(Long userId, UpdateUserRequest request);

    AbilityProfileResponse getProfile(Long userId);

    AbilityProfileResponse updateProfile(Long userId, AbilityProfileRequest request);

    SkillTagResponse addTag(Long userId, SkillTagRequest request);

    /** 更新某项技能的熟练度(1-5) */
    SkillTagResponse updateTagProficiency(Long userId, Long tagId, int proficiency);

    void removeTag(Long userId, Long tagId);

    java.util.List<SkillTagResponse> listTags(Long userId);

    /** 指导教师列表(供团队绑定) */
    java.util.List<UserResponse> listTeachers();

    /** 后台账号管理:分页查询全部账号 */
    com.competition.team.common.PageResult<UserResponse> adminPage(String keyword, String role,
                                                                   Integer pageNum, Integer pageSize);

    /** 后台账号管理:调整账号角色 */
    UserResponse adminUpdateRole(Long operatorId, Long userId, String role);

    /** 后台账号管理:重置账号密码 */
    void adminResetPassword(Long operatorId, Long userId, String password);
}
