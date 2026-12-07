package com.competition.team.controller;

import com.competition.team.common.PageResult;
import com.competition.team.common.Result;
import com.competition.team.dto.request.KnowledgeDocumentRequest;
import com.competition.team.dto.response.KnowledgeDocumentDetail;
import com.competition.team.dto.response.KnowledgeDocumentView;
import com.competition.team.dto.response.KnowledgeStats;
import com.competition.team.dto.response.KnowledgeSyncResult;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.security.RoleGuard;
import com.competition.team.service.interfaces.KnowledgeService;
import com.competition.team.service.interfaces.OperationLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** 知识库管理接口(管理员与指导教师可用) */
@RestController
@RequestMapping("/api/v1/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeService knowledgeService;
    private final AuthenticationFacade authenticationFacade;
    private final RoleGuard roleGuard;
    private final OperationLogService operationLogService;

    @GetMapping("/documents")
    public Result<PageResult<KnowledgeDocumentView>> documents(@RequestParam(required = false) String keyword,
                                                               @RequestParam(required = false) String category,
                                                               @RequestParam(required = false) Integer pageNum,
                                                               @RequestParam(required = false) Integer pageSize) {
        roleGuard.requireTeacher();
        return Result.success(knowledgeService.page(keyword, category, pageNum, pageSize));
    }

    @GetMapping("/documents/{id}")
    public Result<KnowledgeDocumentDetail> detail(@PathVariable Long id) {
        roleGuard.requireTeacher();
        return Result.success(knowledgeService.detail(id));
    }

    @PostMapping("/documents")
    public Result<KnowledgeDocumentView> create(@RequestBody KnowledgeDocumentRequest request) {
        roleGuard.requireTeacher();
        Long userId = authenticationFacade.getCurrentUserId();
        KnowledgeDocumentView view = knowledgeService.create(userId, request);
        operationLogService.record(userId, "KNOWLEDGE_DOC_CREATE", "KNOWLEDGE", view.getId(), view.getTitle());
        return Result.success("文档已创建并完成分块索引", view);
    }

    @PutMapping("/documents/{id}")
    public Result<KnowledgeDocumentView> update(@PathVariable Long id,
                                                @RequestBody KnowledgeDocumentRequest request) {
        roleGuard.requireTeacher();
        KnowledgeDocumentView view = knowledgeService.update(id, request);
        operationLogService.record(authenticationFacade.getCurrentUserId(), "KNOWLEDGE_DOC_UPDATE",
                "KNOWLEDGE", id, view.getTitle());
        return Result.success("文档已更新并重新索引", view);
    }

    @DeleteMapping("/documents/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        roleGuard.requireTeacher();
        knowledgeService.delete(id);
        operationLogService.record(authenticationFacade.getCurrentUserId(), "KNOWLEDGE_DOC_DELETE",
                "KNOWLEDGE", id, "删除知识文档");
        return Result.success("文档已删除", null);
    }

    @PostMapping("/documents/{id}/reindex")
    public Result<KnowledgeDocumentView> reindex(@PathVariable Long id) {
        roleGuard.requireTeacher();
        return Result.success("已重新分块索引", knowledgeService.reindex(id));
    }

    /** 全量重建索引:启用向量模型后为已有文档补充向量 */
    @PostMapping("/reindex-all")
    public Result<Integer> reindexAll() {
        roleGuard.requireTeacher();
        int count = knowledgeService.reindexAll();
        operationLogService.record(authenticationFacade.getCurrentUserId(), "KNOWLEDGE_REINDEX_ALL",
                "KNOWLEDGE", null, "重建 " + count + " 篇文档索引");
        return Result.success("已重建 " + count + " 篇文档的索引", count);
    }

    /** 上传 .md / .txt 文档 */
    @PostMapping("/upload")
    public Result<KnowledgeDocumentView> upload(@RequestParam("file") MultipartFile file,
                                                @RequestParam(required = false) String title,
                                                @RequestParam(required = false) String category) {
        roleGuard.requireTeacher();
        Long userId = authenticationFacade.getCurrentUserId();
        KnowledgeDocumentView view = knowledgeService.upload(userId, file, title, category);
        operationLogService.record(userId, "KNOWLEDGE_DOC_CREATE", "KNOWLEDGE", view.getId(), view.getTitle());
        return Result.success("文档已上传并完成分块索引", view);
    }

    /** 同步竞赛与已通过成果到知识库 */
    @PostMapping("/sync")
    public Result<KnowledgeSyncResult> sync() {
        roleGuard.requireTeacher();
        KnowledgeSyncResult result = knowledgeService.syncPlatform();
        operationLogService.record(authenticationFacade.getCurrentUserId(), "KNOWLEDGE_SYNC", "KNOWLEDGE", null,
                "竞赛 " + result.competitionDocuments() + " 篇、成果 " + result.achievementDocuments() + " 篇");
        return Result.success("平台数据已同步到知识库", result);
    }

    @GetMapping("/stats")
    public Result<KnowledgeStats> stats() {
        roleGuard.requireTeacher();
        return Result.success(knowledgeService.stats());
    }
}
