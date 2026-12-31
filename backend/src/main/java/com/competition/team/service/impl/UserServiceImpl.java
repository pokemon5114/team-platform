package com.competition.team.service.impl;

import com.competition.team.common.PageResult;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.PageUtils;
import com.competition.team.dto.request.*;
import com.competition.team.dto.response.*;
import com.competition.team.entity.AbilityProfile;
import com.competition.team.entity.SkillTag;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.UserRole;
import com.competition.team.matching.TagMatcher;
import com.competition.team.repository.AbilityProfileRepository;
import com.competition.team.repository.SkillTagRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.repository.UserSkillTagRepository;
import com.competition.team.security.JwtTokenProvider;
import com.competition.team.service.interfaces.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final AbilityProfileRepository profileRepository;
    private final SkillTagRepository skillTagRepository;
    private final UserSkillTagRepository userSkillTagRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public UserResponse register(RegisterRequest request) {
        if (userRepository.findByUsername(request.username()) != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "用户名已存在");
        }
        if (StringUtils.hasText(request.studentNo()) && userRepository.findByStudentNo(request.studentNo()) != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "学号已被注册");
        }
        if (StringUtils.hasText(request.email()) && userRepository.findByEmail(request.email()) != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "邮箱已被注册");
        }
        User user = new User();
        user.setUsername(request.username());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRealName(request.realName());
        user.setStudentNo(request.studentNo());
        user.setCollege(request.college());
        user.setGrade(request.grade());
        user.setRole(UserRole.STUDENT);
        user.setEmail(request.email());
        user.setPhone(request.phone());
        userRepository.insert(user);
        return UserResponse.from(userRepository.findById(user.getId()));
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username());
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw BusinessException.of(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        String token = jwtTokenProvider.generateToken(user.getId(), user.getUsername(), user.getRole().name());
        return new LoginResponse(token, UserResponse.from(user));
    }

    @Override
    public UserResponse getCurrentUser(Long userId) {
        return UserResponse.from(requireUser(userId));
    }

    @Override
    public UserResponse getUserDetail(Long userId) {
        return UserResponse.from(requireUser(userId));
    }

    @Override
    public UserResponse updateMe(Long userId, UpdateUserRequest request) {
        User user = requireUser(userId);
        if (StringUtils.hasText(request.email())) {
            User existing = userRepository.findByEmail(request.email());
            if (existing != null && !existing.getId().equals(userId)) {
                throw BusinessException.of(ErrorCode.CONFLICT, "邮箱已被其他账号使用");
            }
        }
        user.setRealName(request.realName());
        user.setCollege(request.college());
        user.setGrade(request.grade());
        user.setEmail(request.email());
        user.setPhone(request.phone());
        userRepository.update(user);
        return UserResponse.from(userRepository.findById(userId));
    }

    @Override
    public AbilityProfileResponse getProfile(Long userId) {
        requireUser(userId);
        return AbilityProfileResponse.from(profileRepository.findByUserId(userId));
    }

    @Override
    public AbilityProfileResponse updateProfile(Long userId, AbilityProfileRequest request) {
        requireUser(userId);
        AbilityProfile profile = profileRepository.findByUserId(userId);
        if (profile == null) {
            profile = new AbilityProfile();
            profile.setUserId(userId);
            profile.setSelfIntro(request.selfIntro());
            profile.setProjectExp(request.projectExp());
            profile.setAwardRecord(request.awardRecord());
            profile.setWeeklyHours(request.weeklyHours() == null ? 0 : request.weeklyHours());
            profileRepository.insert(profile);
        } else {
            profile.setSelfIntro(request.selfIntro());
            profile.setProjectExp(request.projectExp());
            profile.setAwardRecord(request.awardRecord());
            profile.setWeeklyHours(request.weeklyHours() == null ? 0 : request.weeklyHours());
            profileRepository.updateByUserId(profile);
        }
        return AbilityProfileResponse.from(profileRepository.findByUserId(userId));
    }

    @Override
    public SkillTagResponse addTag(Long userId, SkillTagRequest request) {
        requireUser(userId);
        SkillTag tag;
        if (request.tagId() != null) {
            tag = skillTagRepository.findById(request.tagId());
            if (tag == null) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "技能标签不存在");
            }
        } else if (StringUtils.hasText(request.tagName())) {
            tag = skillTagRepository.findByTagName(request.tagName().trim());
            if (tag == null) {
                tag = new SkillTag();
                tag.setTagName(request.tagName().trim());
                tag.setCategory(StringUtils.hasText(request.category()) ? request.category() : "其他");
                skillTagRepository.insert(tag);
            }
        } else {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "tagId 与 tagName 至少提供一个");
        }
        if (userSkillTagRepository.countByUserIdAndTagId(userId, tag.getId()) > 0) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该技能标签已添加");
        }
        userSkillTagRepository.insert(userId, tag.getId(), TagMatcher.DEFAULT_PROFICIENCY);
        SkillTag saved = tag;
        return SkillTagResponse.from(withProficiency(saved, TagMatcher.DEFAULT_PROFICIENCY));
    }

    @Override
    public SkillTagResponse updateTagProficiency(Long userId, Long tagId, int proficiency) {
        requireUser(userId);
        if (proficiency < 1 || proficiency > TagMatcher.MAX_PROFICIENCY) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR,
                    "熟练度取值范围为 1-5");
        }
        if (userSkillTagRepository.countByUserIdAndTagId(userId, tagId) == 0) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "未添加该技能标签");
        }
        userSkillTagRepository.updateProficiency(userId, tagId, proficiency);
        SkillTag tag = skillTagRepository.findById(tagId);
        return SkillTagResponse.from(withProficiency(tag, proficiency));
    }

    @Override
    public void removeTag(Long userId, Long tagId) {
        requireUser(userId);
        if (userSkillTagRepository.countByUserIdAndTagId(userId, tagId) == 0) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "未添加该技能标签");
        }
        userSkillTagRepository.deleteByUserIdAndTagId(userId, tagId);
    }

    @Override
    public List<SkillTagResponse> listTags(Long userId) {
        requireUser(userId);
        return userSkillTagRepository.findTagsWithProficiencyByUserId(userId).stream()
                .map(SkillTagResponse::from)
                .toList();
    }

    /** 给标签视图补上熟练度 */
    private SkillTag withProficiency(SkillTag tag, int proficiency) {
        if (tag == null) {
            return null;
        }
        tag.setProficiency(proficiency);
        return tag;
    }

    @Override
    public List<UserResponse> listTeachers() {
        return userRepository.findAllTeachers().stream().map(UserResponse::from).toList();
    }

    @Override
    public PageResult<UserResponse> adminPage(String keyword, String role, Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        String roleFilter = StringUtils.hasText(role) ? role.toUpperCase() : null;
        long total = userRepository.countSearch(keyword, roleFilter);
        List<UserResponse> list = userRepository
                .search(keyword, roleFilter, PageUtils.offset(num, size), size)
                .stream().map(UserResponse::from).toList();
        return PageResult.of(total, num, size, list);
    }

    @Override
    public UserResponse adminUpdateRole(Long operatorId, Long userId, String role) {
        User user = requireUser(userId);
        if (userId.equals(operatorId)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "不能修改自己的角色");
        }
        UserRole target;
        try {
            target = UserRole.valueOf(role == null ? "" : role.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "角色不合法");
        }
        if (user.getRole() == UserRole.ADMIN && target != UserRole.ADMIN && userRepository.findAdminIds().size() <= 1) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "至少要保留一名管理员");
        }
        userRepository.updateRole(userId, target);
        return UserResponse.from(userRepository.findById(userId));
    }

    @Override
    public void adminResetPassword(Long operatorId, Long userId, String password) {
        requireUser(userId);
        if (!StringUtils.hasText(password) || password.length() < 6) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "新密码至少 6 位");
        }
        userRepository.updatePassword(userId, passwordEncoder.encode(password));
    }

    private User requireUser(Long userId) {
        User user = userRepository.findById(userId);
        if (user == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }
}
