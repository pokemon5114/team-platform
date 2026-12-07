package com.competition.team.service.impl;

import com.competition.team.common.PageResult;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.PageUtils;
import com.competition.team.common.util.VectorUtils;
import com.competition.team.dto.request.KnowledgeDocumentRequest;
import com.competition.team.dto.response.KnowledgeChunkDetail;
import com.competition.team.dto.response.KnowledgeDocumentDetail;
import com.competition.team.dto.response.KnowledgeDocumentView;
import com.competition.team.dto.response.KnowledgeStats;
import com.competition.team.dto.response.KnowledgeSyncResult;
import com.competition.team.entity.Achievement;
import com.competition.team.entity.Competition;
import com.competition.team.entity.KnowledgeChunk;
import com.competition.team.entity.KnowledgeDocument;
import com.competition.team.repository.KnowledgeChunkRepository;
import com.competition.team.repository.KnowledgeDocumentRepository;
import com.competition.team.repository.KnowledgeSourceRepository;
import com.competition.team.service.interfaces.AiConfigService;
import com.competition.team.service.interfaces.KnowledgeService;
import com.competition.team.service.interfaces.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 知识库实现:文档入库后按配置的分块大小切分,配置了大模型时同时生成向量,
 * 否则保留空向量,检索阶段自动使用关键词重合度。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeServiceImpl implements KnowledgeService {

    private static final int MAX_CONTENT_BYTES = 60_000;
    private static final int MAX_TITLE_LENGTH = 200;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Map<String, String> ACHIEVEMENT_CATEGORY = Map.of(
            "DOCUMENT", "文档", "CODE", "源码", "DATA", "数据集", "AWARD", "获奖证明", "OTHER", "其他");

    private final KnowledgeDocumentRepository documentRepository;
    private final KnowledgeChunkRepository chunkRepository;
    private final KnowledgeSourceRepository sourceRepository;
    private final KnowledgeChunkCache chunkCache;
    private final AiClient aiClient;
    private final AiConfigService aiConfigService;
    private final SystemConfigService systemConfigService;

    @Override
    public PageResult<KnowledgeDocumentView> page(String keyword, String category, Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        long total = documentRepository.count(keyword, category);
        List<KnowledgeDocumentView> list = documentRepository.page(keyword, category,
                PageUtils.offset(num, size), size);
        return PageResult.of(total, num, size, list);
    }

    @Override
    public KnowledgeDocumentDetail detail(Long id) {
        KnowledgeDocumentDetail detail = documentRepository.findDetailById(id);
        if (detail == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "知识文档不存在");
        }
        return detail;
    }

    @Override
    public KnowledgeChunkDetail chunkDetail(Long id) {
        KnowledgeChunkDetail detail = chunkRepository.findDetailById(id);
        if (detail == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "知识片段不存在或已被删除");
        }
        return detail;
    }

    @Override
    @Transactional
    public KnowledgeDocumentView create(Long userId, KnowledgeDocumentRequest request) {
        String title = requireText(request.title(), "文档标题不能为空", MAX_TITLE_LENGTH,
                "文档标题不能超过 " + MAX_TITLE_LENGTH + " 字");
        String content = requireContent(request.content());
        KnowledgeDocument document = new KnowledgeDocument();
        document.setTitle(title);
        document.setCategory(defaultCategory(request.category()));
        document.setContent(content);
        document.setSourceType("FILE".equalsIgnoreCase(request.sourceType()) ? "FILE" : "MANUAL");
        document.setSourceId(null);
        document.setUploaderId(userId);
        document.setChunkCount(0);
        documentRepository.insert(document);
        indexDocument(document);
        return documentRepository.findViewById(document.getId());
    }

    @Override
    @Transactional
    public KnowledgeDocumentView update(Long id, KnowledgeDocumentRequest request) {
        KnowledgeDocument document = requireDocument(id);
        document.setTitle(requireText(request.title(), "文档标题不能为空", MAX_TITLE_LENGTH,
                "文档标题不能超过 " + MAX_TITLE_LENGTH + " 字"));
        document.setCategory(defaultCategory(request.category()));
        document.setContent(requireContent(request.content()));
        documentRepository.update(document);
        indexDocument(document);
        return documentRepository.findViewById(id);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        requireDocument(id);
        chunkRepository.deleteByDocumentId(id);
        documentRepository.deleteById(id);
        chunkCache.invalidate();
    }

    @Override
    @Transactional
    public KnowledgeDocumentView reindex(Long id) {
        KnowledgeDocument document = requireDocument(id);
        indexDocument(document);
        return documentRepository.findViewById(id);
    }

    @Override
    @Transactional
    public int reindexAll() {
        List<KnowledgeDocument> documents = documentRepository.findAll();
        for (KnowledgeDocument document : documents) {
            indexDocument(document);
        }
        return documents.size();
    }

    @Override
    @Transactional
    public KnowledgeDocumentView upload(Long userId, MultipartFile file, String title, String category) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "上传的文件为空，请重新选择");
        }
        String original = file.getOriginalFilename() == null ? "document.txt" : file.getOriginalFilename();
        // 部分浏览器会附带本地路径,只保留文件名,避免标题里出现盘符
        original = original.replace('\\', '/');
        int slash = original.lastIndexOf('/');
        if (slash >= 0) {
            original = original.substring(slash + 1);
        }
        if (original.isEmpty()) {
            original = "document";
        }
        int dot = original.lastIndexOf('.');
        String extension = dot > 0 ? original.substring(dot).toLowerCase() : "";
        boolean textFile = extension.equals(".md") || extension.equals(".txt");
        boolean pdfFile = extension.equals(".pdf");
        boolean docxFile = extension.equals(".docx");
        if (!textFile && !pdfFile && !docxFile) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "知识库仅支持 .md / .txt / .pdf / .docx 文件");
        }
        long maxBytes = textFile ? 1024 * 1024 : 5 * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR,
                    "知识文档不能超过 " + (textFile ? "1MB" : "5MB"));
        }
        String content;
        try {
            byte[] bytes = file.getBytes();
            content = textFile ? decodeText(bytes) : extractText(extension, bytes);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("知识文档读取失败: {}", e.getMessage());
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "文档读取失败，请确认文件未损坏且格式与扩展名一致");
        }
        content = sanitizeText(content);
        if (content.isEmpty()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, (pdfFile || docxFile)
                    ? "未从文档中提取到文字，可能是扫描件或纯图片文件，请改用文本版或手动录入正文"
                    : "文档内容为空，请检查文件后重试");
        }
        String finalTitle;
        if (title == null || title.isBlank()) {
            String baseTitle = dot > 0 ? original.substring(0, dot) : original;
            finalTitle = baseTitle.length() > MAX_TITLE_LENGTH
                    ? baseTitle.substring(0, MAX_TITLE_LENGTH) : baseTitle;
        } else {
            finalTitle = title.trim();
        }
        KnowledgeDocumentRequest request = new KnowledgeDocumentRequest(
                finalTitle, category, content, "FILE", null);
        return create(userId, request);
    }

    @Override
    @Transactional
    public KnowledgeSyncResult syncPlatform() {
        Set<Long> competitionIds = new HashSet<>();
        int competitionCount = 0;
        for (Competition competition : sourceRepository.listCompetitions()) {
            competitionIds.add(competition.getId());
            upsertSourceDocument("COMPETITION", competition.getId(),
                    "竞赛｜" + competition.getName(), "竞赛规则", competitionContent(competition));
            competitionCount++;
        }
        Set<Long> achievementIds = new HashSet<>();
        int achievementCount = 0;
        for (Achievement achievement : sourceRepository.listApprovedAchievements()) {
            achievementIds.add(achievement.getId());
            upsertSourceDocument("ACHIEVEMENT", achievement.getId(),
                    "成果｜" + achievement.getName(), "成果案例", achievementContent(achievement));
            achievementCount++;
        }
        int removed = removeStaleSourceDocuments("COMPETITION", competitionIds)
                + removeStaleSourceDocuments("ACHIEVEMENT", achievementIds);
        if (removed > 0) {
            log.info("知识库同步清理: 删除 {} 篇已失效的平台来源文档", removed);
        }
        KnowledgeSyncResult result = new KnowledgeSyncResult(competitionCount, achievementCount,
                documentRepository.countAll(), chunkRepository.countAll());
        recordSyncResult(competitionCount, achievementCount, removed, result);
        return result;
    }

    @Override
    public KnowledgeStats stats() {
        return new KnowledgeStats(documentRepository.countAll(), chunkRepository.countAll(),
                documentRepository.countPlatformDocuments(),
                "ON".equalsIgnoreCase(systemConfigService.getString("knowledge.sync.enabled")),
                systemConfigService.getString("knowledge.sync.cron"),
                systemConfigService.getString("knowledge.sync.last.time"),
                systemConfigService.getString("knowledge.sync.last.status"),
                systemConfigService.getString("knowledge.sync.last.result"));
    }

    /** 记录最近一次同步结果,供管理后台知识库页展示 */
    private void recordSyncResult(int competitionCount, int achievementCount, int removed,
                                  KnowledgeSyncResult result) {
        StringBuilder summary = new StringBuilder();
        summary.append("竞赛 ").append(competitionCount).append(" 篇、成果 ")
                .append(achievementCount).append(" 篇");
        if (removed > 0) {
            summary.append("，清理失效 ").append(removed).append(" 篇");
        }
        summary.append("；当前 ").append(result.totalDocuments()).append(" 篇文档 / ")
                .append(result.totalChunks()).append(" 个片段");
        systemConfigService.setValue("knowledge.sync.last.time",
                LocalDateTime.now().format(TIME_FORMAT));
        systemConfigService.setValue("knowledge.sync.last.status", "SUCCESS");
        systemConfigService.setValue("knowledge.sync.last.result", summary.toString());
    }

    /** 文本文件按 UTF-8 严格解码,失败时回退 GBK,并去掉 UTF-8 BOM */
    private String decodeText(byte[] bytes) {
        int offset = 0;
        if (bytes.length >= 3 && bytes[0] == (byte) 0xEF
                && bytes[1] == (byte) 0xBB && bytes[2] == (byte) 0xBF) {
            offset = 3;
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, offset, bytes.length - offset))
                    .toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, offset, bytes.length - offset, Charset.forName("GBK"));
        }
    }

    /** 去掉空字符与控制类边界问题,统一换行并裁剪首尾空白 */
    private String sanitizeText(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\u0000", "")
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .trim();
    }

    /** 解析 PDF / Word(.docx) 文本;加密与空文本给出明确提示 */
    private String extractText(String extension, byte[] bytes) {
        try {
            if (".pdf".equals(extension)) {
                try (PDDocument document = PDDocument.load(bytes)) {
                    return new PDFTextStripper().getText(document);
                }
            }
            if (".docx".equals(extension)) {
                StringBuilder builder = new StringBuilder();
                try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
                    for (XWPFParagraph paragraph : document.getParagraphs()) {
                        builder.append(paragraph.getText()).append('\n');
                    }
                    for (XWPFTable table : document.getTables()) {
                        for (XWPFTableRow row : table.getRows()) {
                            for (XWPFTableCell cell : row.getTableCells()) {
                                builder.append(cell.getText()).append('\t');
                            }
                            builder.append('\n');
                        }
                    }
                }
                return builder.toString();
            }
        } catch (InvalidPasswordException e) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "PDF 已加密，请解除密码后再上传");
        } catch (Exception e) {
            log.warn("知识文档解析失败: {}", e.getMessage());
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "文档解析失败，请确认文件未损坏且格式与扩展名一致");
        }
        return "";
    }

    private void upsertSourceDocument(String sourceType, Long sourceId, String title, String category, String content) {
        KnowledgeDocument document = documentRepository.findBySource(sourceType, sourceId);
        if (document == null) {
            document = new KnowledgeDocument();
            document.setTitle(title);
            document.setCategory(category);
            document.setContent(content);
            document.setSourceType(sourceType);
            document.setSourceId(sourceId);
            document.setUploaderId(null);
            document.setChunkCount(0);
            documentRepository.insert(document);
        } else {
            document.setTitle(title);
            document.setCategory(category);
            document.setContent(content);
            documentRepository.update(document);
        }
        indexDocument(document);
    }

    /** 清理源对象已删除(或成果不再通过)的平台同步文档 */
    private int removeStaleSourceDocuments(String sourceType, Set<Long> validSourceIds) {
        int removed = 0;
        for (KnowledgeDocument document : documentRepository.findBySourceType(sourceType)) {
            if (document.getSourceId() != null && validSourceIds.contains(document.getSourceId())) {
                continue;
            }
            chunkRepository.deleteByDocumentId(document.getId());
            documentRepository.deleteById(document.getId());
            chunkCache.invalidate();
            removed++;
        }
        return removed;
    }

    /** 分块 + 可选向量化 */
    private void indexDocument(KnowledgeDocument document) {
        List<String> pieces = chunkText(document.getContent());
        chunkRepository.deleteByDocumentId(document.getId());
        List<float[]> vectors = aiClient.embed(pieces);
        int seq = 0;
        for (String piece : pieces) {
            KnowledgeChunk chunk = new KnowledgeChunk();
            chunk.setDocumentId(document.getId());
            chunk.setSeqNo(seq);
            chunk.setContent(piece);
            if (vectors != null && vectors.size() == pieces.size()) {
                chunk.setEmbedding(VectorUtils.toJson(vectors.get(seq)));
            }
            chunkRepository.insert(chunk);
            seq++;
        }
        documentRepository.updateChunkCount(document.getId(), pieces.size());
        // 分块已重建,通知检索缓存下次访问时重新加载
        chunkCache.invalidate();
    }

    /** 按配置的分块大小与重叠切分,尽量在句末或换行处切开 */
    private List<String> chunkText(String content) {
        List<String> pieces = new ArrayList<>();
        String text = content == null ? "" : content.replace("\r\n", "\n").trim();
        if (text.isEmpty()) {
            return pieces;
        }
        int chunkSize = aiConfigService.chunkSize();
        int overlap = Math.min(aiConfigService.chunkOverlap(), chunkSize / 2);
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(text.length(), start + chunkSize);
            if (end < text.length()) {
                int boundary = -1;
                for (int i = end; i > start + chunkSize * 2 / 3; i--) {
                    char ch = text.charAt(i - 1);
                    if (ch == '。' || ch == '！' || ch == '？' || ch == '；' || ch == '\n' || ch == '.') {
                        boundary = i;
                        break;
                    }
                }
                if (boundary > start) {
                    end = boundary;
                }
            }
            String piece = text.substring(start, end).trim();
            if (!piece.isEmpty()) {
                pieces.add(piece);
            }
            if (end >= text.length()) {
                break;
            }
            start = Math.max(end - overlap, start + 1);
        }
        return pieces;
    }

    private String competitionContent(Competition competition) {
        StringBuilder builder = new StringBuilder();
        builder.append("《").append(competition.getName()).append("》\n");
        builder.append("赛季：").append(value(competition.getSeason())).append('\n');
        builder.append("类别：").append(value(competition.getCategory())).append('\n');
        builder.append("报名时间：").append(format(competition.getSignUpStart()))
                .append(" 至 ").append(format(competition.getSignUpEnd())).append('\n');
        builder.append("最大团队人数：").append(competition.getMaxTeamSize() == null
                ? "未限制" : competition.getMaxTeamSize()).append('\n');
        builder.append("竞赛状态：").append(competition.getStatus() == null
                ? "未知" : competition.getStatus().name()).append('\n');
        builder.append("竞赛简介：").append(value(competition.getDescription())).append('\n');
        builder.append("说明：报名截止后，系统会自动关闭该竞赛下仍在招募的团队与开放岗位，并失效待处理申请。");
        return builder.toString();
    }

    private String achievementContent(Achievement achievement) {
        StringBuilder builder = new StringBuilder();
        builder.append("《").append(achievement.getName()).append("》\n");
        builder.append("成果分类：").append(ACHIEVEMENT_CATEGORY.getOrDefault(
                achievement.getCategory(), value(achievement.getCategory()))).append('\n');
        builder.append("获奖级别：").append(value(achievement.getAwardLevel())).append('\n');
        builder.append("奖项名称：").append(value(achievement.getAwardName())).append('\n');
        builder.append("证书编号：").append(value(achievement.getCertificateNo())).append('\n');
        builder.append("获奖日期：").append(achievement.getAwardDate() == null
                ? "未填写" : achievement.getAwardDate().toString()).append('\n');
        builder.append("成果说明：").append(value(achievement.getDescription())).append('\n');
        return builder.toString();
    }

    private String format(java.time.LocalDateTime time) {
        return time == null ? "未设置" : time.format(TIME_FORMAT);
    }

    private String value(String text) {
        return text == null || text.isBlank() ? "未填写" : text;
    }

    private KnowledgeDocument requireDocument(Long id) {
        KnowledgeDocument document = documentRepository.findById(id);
        if (document == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "知识文档不存在");
        }
        return document;
    }

    private String requireText(String value, String emptyMessage, int max, String tooLongMessage) {
        if (value == null || value.isBlank()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, emptyMessage);
        }
        String text = value.trim();
        if (text.length() > max) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, tooLongMessage);
        }
        return text;
    }

    private String requireContent(String content) {
        if (content == null || content.isBlank()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "文档内容不能为空");
        }
        if (content.getBytes(StandardCharsets.UTF_8).length > MAX_CONTENT_BYTES) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR,
                    "文档正文超过 6 万字节（约 2 万字），请拆分后分多篇录入");
        }
        return content.trim();
    }

    private String defaultCategory(String category) {
        return category == null || category.isBlank() ? "平台指南" : category.trim();
    }
}
