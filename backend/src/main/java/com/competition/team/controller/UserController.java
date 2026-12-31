package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.request.*;
import com.competition.team.dto.response.*;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 用户管理接口 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AuthenticationFacade authenticationFacade;

    @GetMapping("/me")
    public Result<UserResponse> me() {
        return Result.success(userService.getCurrentUser(authenticationFacade.getCurrentUserId()));
    }

    @PutMapping("/me")
    public Result<UserResponse> updateMe(@Valid @RequestBody UpdateUserRequest request) {
        return Result.success("更新成功", userService.updateMe(authenticationFacade.getCurrentUserId(), request));
    }

    @GetMapping("/me/profile")
    public Result<AbilityProfileResponse> myProfile() {
        return Result.success(userService.getProfile(authenticationFacade.getCurrentUserId()));
    }

    @PutMapping("/me/profile")
    public Result<AbilityProfileResponse> updateMyProfile(@Valid @RequestBody AbilityProfileRequest request) {
        return Result.success("更新成功",
                userService.updateProfile(authenticationFacade.getCurrentUserId(), request));
    }

    @PostMapping("/me/tags")
    public Result<SkillTagResponse> addTag(@Valid @RequestBody SkillTagRequest request) {
        return Result.success("添加成功",
                userService.addTag(authenticationFacade.getCurrentUserId(), request));
    }

    @GetMapping("/me/tags")
    public Result<List<SkillTagResponse>> myTags() {
        return Result.success(userService.listTags(authenticationFacade.getCurrentUserId()));
    }

    @DeleteMapping("/me/tags/{tagId}")
    public Result<Void> removeTag(@PathVariable Long tagId) {
        userService.removeTag(authenticationFacade.getCurrentUserId(), tagId);
        return Result.success("删除成功", null);
    }

    /** 更新某项技能的熟练度(1-5),熟练度参与匹配算法的技能维度加权 */
    @PutMapping("/me/tags/{tagId}/proficiency")
    public Result<SkillTagResponse> updateTagProficiency(@PathVariable Long tagId,
                                                         @Valid @RequestBody UpdateProficiencyRequest request) {
        return Result.success("熟练度已更新",
                userService.updateTagProficiency(authenticationFacade.getCurrentUserId(),
                        tagId, request.proficiency()));
    }

    @GetMapping("/teachers")
    public Result<List<UserResponse>> teachers() {
        return Result.success(userService.listTeachers());
    }

    @GetMapping("/{id}")
    public Result<UserResponse> detail(@PathVariable Long id) {
        return Result.success(userService.getUserDetail(id));
    }

    @GetMapping("/{id}/profile")
    public Result<AbilityProfileResponse> profile(@PathVariable Long id) {
        return Result.success(userService.getProfile(id));
    }

    @GetMapping("/{id}/tags")
    public Result<List<SkillTagResponse>> tags(@PathVariable Long id) {
        return Result.success(userService.listTags(id));
    }
}
