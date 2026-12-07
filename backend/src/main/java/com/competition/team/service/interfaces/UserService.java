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

    void removeTag(Long userId, Long tagId);

    java.util.List<SkillTagResponse> listTags(Long userId);

    /** 指导教师列表(供团队绑定) */
    java.util.List<UserResponse> listTeachers();
}
