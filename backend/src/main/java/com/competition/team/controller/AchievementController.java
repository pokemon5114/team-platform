package com.competition.team.controller;

import com.competition.team.common.PageResult;
import com.competition.team.common.Result;
import com.competition.team.dto.request.CreateAchievementRequest;
import com.competition.team.dto.request.ReviewAchievementRequest;
import com.competition.team.dto.response.AchievementView;
import com.competition.team.entity.enums.AchievementStatus;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.security.RoleGuard;
import com.competition.team.service.interfaces.AchievementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** 成果管理接口 */
@RestController
@RequestMapping("/api/v1/achievements")
@RequiredArgsConstructor
public class AchievementController {

    private final AchievementService achievementService;
    private final AuthenticationFacade authenticationFacade;
    private final RoleGuard roleGuard;

    /** 新建成果 */
    @PostMapping
    public Result<AchievementView> create(@Valid @RequestBody CreateAchievementRequest request) {
        return Result.success("成果已创建",
                achievementService.create(authenticationFacade.getCurrentUserId(), request));
    }

    /** 上传/替换附件 */
    @PostMapping("/{id}/file")
    public Result<AchievementView> upload(@PathVariable Long id,
                                          @RequestParam("file") MultipartFile file) {
        return Result.success("附件已上传",
                achievementService.uploadFile(authenticationFacade.getCurrentUserId(), id, file));
    }

    /** 成果列表(可按项目、审核状态过滤);教师仅可见绑定团队的成果,学生仅可见本人参与的成果 */
    @GetMapping
    public Result<PageResult<AchievementView>> list(@RequestParam(required = false) Long projectId,
                                                    @RequestParam(required = false) AchievementStatus status,
                                                    @RequestParam(required = false) Integer pageNum,
                                                    @RequestParam(required = false) Integer pageSize) {
        if (roleGuard.isTeacher()) {
            return Result.success(achievementService.pageForTeacher(
                    authenticationFacade.getCurrentUserId(), projectId, status, pageNum, pageSize));
        }
        if (roleGuard.isAdmin()) {
            return Result.success(achievementService.page(projectId, status, pageNum, pageSize));
        }
        return Result.success(achievementService.pageForMember(authenticationFacade.getCurrentUserId(),
                projectId, status, pageNum, pageSize));
    }

    /** 审核成果(项目/团队负责人、指导教师或管理员) */
    @PutMapping("/{id}/review")
    public Result<AchievementView> review(@PathVariable Long id,
                                          @Valid @RequestBody ReviewAchievementRequest request) {
        return Result.success(request.approved() ? "成果审核通过" : "成果已驳回",
                achievementService.review(authenticationFacade.getCurrentUserId(), id,
                        request.approved(), request.note()));
    }

    /** 我上传的成果 */
    @GetMapping("/mine")
    public Result<PageResult<AchievementView>> mine(@RequestParam(required = false) Integer pageNum,
                                                    @RequestParam(required = false) Integer pageSize) {
        return Result.success(achievementService.mine(authenticationFacade.getCurrentUserId(), pageNum, pageSize));
    }

    /** 成果详情 */
    @GetMapping("/{id}")
    public Result<AchievementView> detail(@PathVariable Long id) {
        return Result.success(achievementService.detail(id));
    }

    /** 下载附件 */
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        AchievementView achievement = achievementService.detail(id);
        Resource resource = achievementService.download(id);
        String fileName = achievement.getFileName() == null ? "attachment" : achievement.getFileName();
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }

    /** 删除成果 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        achievementService.delete(authenticationFacade.getCurrentUserId(), id);
        return Result.success("成果已删除", null);
    }
}
