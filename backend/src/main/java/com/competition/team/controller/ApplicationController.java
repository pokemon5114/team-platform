package com.competition.team.controller;

import com.competition.team.common.PageResult;
import com.competition.team.common.Result;
import com.competition.team.common.util.FileStorage;
import com.competition.team.dto.request.ApplicationRequest;
import com.competition.team.dto.request.ReviewRequest;
import com.competition.team.dto.response.ApplicationView;
import com.competition.team.dto.response.EligibilityResponse;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.ApplicationService;
import com.competition.team.service.interfaces.EligibilityService;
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
import java.util.LinkedHashMap;
import java.util.Map;

/** 申请管理接口(含团队成员申请列表) */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplicationService applicationService;
    private final EligibilityService eligibilityService;
    private final AuthenticationFacade authenticationFacade;
    private final FileStorage fileStorage;

    /** 申请资格预检:能力档案完整度、技能覆盖率、剩余名额与候补提示 */
    @GetMapping("/recruitments/{recruitmentId}/eligibility")
    public Result<EligibilityResponse> eligibility(@PathVariable Long recruitmentId) {
        return Result.success(eligibilityService.check(
                authenticationFacade.getCurrentUserId(), recruitmentId));
    }

    /** 上传申请佐证附件,返回文件名与存储路径,提交申请时一并带上 */
    @PostMapping("/applications/evidence")
    public Result<Map<String, String>> uploadEvidence(@RequestParam("file") MultipartFile file) {
        String path = fileStorage.store(file);
        Map<String, String> data = new LinkedHashMap<>();
        data.put("fileName", file.getOriginalFilename());
        data.put("path", path);
        return Result.success("附件上传成功", data);
    }

    @PostMapping("/applications")
    public Result<ApplicationView> submit(@Valid @RequestBody ApplicationRequest request) {
        return Result.success("申请提交成功",
                applicationService.submit(authenticationFacade.getCurrentUserId(), request));
    }

    @GetMapping("/applications/my")
    public Result<PageResult<ApplicationView>> my(@RequestParam(required = false) Integer pageNum,
                                                  @RequestParam(required = false) Integer pageSize) {
        return Result.success(
                applicationService.myApplications(authenticationFacade.getCurrentUserId(), pageNum, pageSize));
    }

    /** 我的待处理申请数(待审核 + 候补) */
    @GetMapping("/applications/my/pending-count")
    public Result<Long> myPendingCount() {
        return Result.success(applicationService.myPendingCount(authenticationFacade.getCurrentUserId()));
    }

    @DeleteMapping("/applications/{id}")
    public Result<Void> cancel(@PathVariable Long id) {
        applicationService.cancel(authenticationFacade.getCurrentUserId(), id);
        return Result.success("申请已取消", null);
    }

    @PutMapping("/applications/{id}/review")
    public Result<ApplicationView> review(@PathVariable Long id, @Valid @RequestBody ReviewRequest request) {
        return Result.success("审核完成",
                applicationService.review(authenticationFacade.getCurrentUserId(), id, request));
    }

    /** 下载申请佐证附件(队长或申请人本人) */
    @GetMapping("/applications/{id}/evidence")
    public ResponseEntity<Resource> downloadEvidence(@PathVariable Long id) {
        ApplicationService.Evidence evidence = applicationService.downloadEvidence(
                authenticationFacade.getCurrentUserId(), id);
        String encoded = URLEncoder.encode(evidence.fileName(), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(evidence.resource());
    }

    @GetMapping("/teams/{teamId}/applications")
    public Result<PageResult<ApplicationView>> teamApplications(@PathVariable Long teamId,
                                                                @RequestParam(required = false) Integer pageNum,
                                                                @RequestParam(required = false) Integer pageSize) {
        return Result.success(
                applicationService.teamApplications(authenticationFacade.getCurrentUserId(), teamId, pageNum, pageSize));
    }
}
