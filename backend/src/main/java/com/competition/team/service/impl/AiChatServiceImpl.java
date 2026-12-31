package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.JsonUtils;
import com.competition.team.common.util.VectorUtils;
import com.competition.team.dto.request.AiChatRequest;
import com.competition.team.dto.response.AiChatMessageView;
import com.competition.team.dto.response.AiChatResponse;
import com.competition.team.dto.response.AiFeedbackRow;
import com.competition.team.dto.response.AiQualityView;
import com.competition.team.dto.response.AiSessionView;
import com.competition.team.dto.response.AiSourceView;
import com.competition.team.entity.AiChatMessage;
import com.competition.team.entity.AiChatSession;
import com.competition.team.repository.AiChatMessageRepository;
import com.competition.team.repository.AiChatSessionRepository;
import com.competition.team.service.interfaces.AiChatService;
import com.competition.team.service.interfaces.AiConfigService;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * AI 助手实现:
 * 优先调用 OpenAI 兼容大模型;未配置或调用失败时,用本地知识库检索结果组织回答,
 * 保证离线演示环境也能给出有来源、可追溯的答复。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiChatServiceImpl implements AiChatService {

    private static final String SYSTEM_PROMPT = """
            你是“高校双向组队与项目过程管理平台”的智能助理。
            回答规则：
            1. 涉及“我的/我负责/我加入/我参与”等个人问题时，必须优先使用《当前用户数据》，不得编造个人记录；团队、项目、任务、申请、邀请、成果、测评、通知、志愿是不同字段，不得互相混淆，例如不能把团队名当作项目名；
            2. 平台规则问题必须以《知识库资料》为准，禁止使用资料之外的知识或自行推测；
            3. 先识别问题中的时间、状态、角色等前提条件，只采用与前提完全对应的内容；
            4. 回答正文中禁止出现任何来源标注，例如“依据片段”“根据片段”“参考片段”“片段1”“依据：”等字样，直接给出结论；
            5. 不得把“报名期间”“报名截止后”“团队满员”等不同条件的规则混用；
            6. 若个人问题在《当前用户数据》中明确为“暂无”，直接回答暂无；只有平台规则问题且片段不足时，才回复“知识库暂未收录该规则”；
            7. 先用一句话给出结论，再用不超过 5 条要点说明；使用简体中文，不要输出表格。""";

    private static final int MAX_QUESTION_LENGTH = 1000;
    private static final int HISTORY_TURNS = 6;
    private static final int HISTORY_CONTENT_LIMIT = 400;
    /** 匹配“依据片段1”“（根据片段 2）”“参考片段”等来源标注,输出前统一剔除 */
    private static final Pattern SOURCE_CITATION = Pattern.compile(
            "[（(]\\s*(?:(?:依据|根据|参考)\\s*(?:知识库)?\\s*)?片段\\s*\\d+\\s*[）)]" +
                    "|(?:依据|根据|参考)\\s*(?:知识库)?\\s*片段\\s*\\d*");

    private final AiChatMessageRepository messageRepository;
    private final AiChatSessionRepository sessionRepository;
    private final KnowledgeChunkCache chunkCache;
    private final AiClient aiClient;
    private final AiConfigService aiConfigService;
    private final AiRateLimiter aiRateLimiter;
    private final JdbcTemplate jdbc;

    @Override
    @Transactional
    public AiChatResponse chat(Long userId, AiChatRequest request) {
        String question = request == null || request.question() == null ? "" : request.question().trim();
        if (question.isEmpty()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "请输入要咨询的问题");
        }
        if (question.length() > MAX_QUESTION_LENGTH) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "问题过长，请控制在 1000 字以内");
        }
        aiRateLimiter.check(userId);
        long startedAt = System.nanoTime();
        AiChatSession session = resolveSession(userId, request.sessionId(), question);
        List<AiClient.ChatTurn> history = recentTurns(userId, session.getId());
        saveMessage(userId, session.getId(), "USER", question, null, null);

        List<AiSourceView> sources = retrieve(question, aiConfigService.maxContextChunks());
        String userContext = buildUserContext(userId);
        String answer = null;
        String mode = "LOCAL";
        String status;
        if (aiClient.chatConfigured()) {
            String reply = aiClient.chat(SYSTEM_PROMPT, history, buildPrompt(question, sources, userContext));
            String cleaned = reply == null ? null : stripSourceCitations(reply.trim());
            if (cleaned != null && !cleaned.isBlank()) {
                answer = cleaned;
                mode = "LLM";
                status = "SUCCESS";
            } else {
                status = "FALLBACK";
            }
        } else {
            status = "LOCAL";
        }
        if (answer == null) {
            answer = localAnswer(question, sources, userContext);
        }
        List<AiSourceView> responseSources = isPersonalQuestion(question) ? List.of() : sources;
        AiChatMessage assistant = saveMessage(userId, session.getId(), "ASSISTANT", answer, mode,
                JsonUtils.write(responseSources), elapsedMillis(startedAt),
                estimateTokens(question) + estimateTokens(answer), status);
        sessionRepository.touch(session.getId());
        return new AiChatResponse(assistant.getId(), answer, mode, responseSources, LocalDateTime.now(),
                session.getId());
    }

    @Override
    public void chatStream(Long userId, AiChatRequest request, SseEmitter emitter) {
        // 客户端断开、主动停止或超时后置为 true,用于终止上游大模型流式消费
        AtomicBoolean cancelled = new AtomicBoolean(false);
        emitter.onTimeout(() -> {
            cancelled.set(true);
            emitter.complete();
        });
        emitter.onError(error -> cancelled.set(true));
        emitter.onCompletion(() -> cancelled.set(true));
        try {
            String question = request == null || request.question() == null ? "" : request.question().trim();
            if (question.isEmpty()) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "请输入要咨询的问题");
            }
            if (question.length() > MAX_QUESTION_LENGTH) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "问题过长，请控制在 1000 字以内");
            }
            aiRateLimiter.check(userId);
            long startedAt = System.nanoTime();
            AiChatSession session = resolveSession(userId, request.sessionId(), question);
            List<AiClient.ChatTurn> history = recentTurns(userId, session.getId());
            saveMessage(userId, session.getId(), "USER", question, null, null);

            List<AiSourceView> sources = retrieve(question, aiConfigService.maxContextChunks());
            List<AiSourceView> responseSources = isPersonalQuestion(question) ? List.of() : sources;
            String userContext = buildUserContext(userId);
            if (!sendEvent(emitter, Map.of("type", "session",
                    "sessionId", session.getId(), "title", session.getTitle()))) {
                return;
            }
            if (!sendEvent(emitter, Map.of("type", "sources", "sources", responseSources))) {
                return;
            }

            StringBuilder answer = new StringBuilder();
            StringBuilder pending = new StringBuilder();
            String mode = "LOCAL";
            String status;
            if (aiClient.chatConfigured()) {
                try {
                    aiClient.chatStream(SYSTEM_PROMPT, history,
                            buildPrompt(question, sources, userContext), delta -> {
                                pending.append(delta);
                                // 保留尾部若干字符,避免来源标注被拆到两个分片里
                                int cut = pending.length() - 24;
                                if (cut > 0) {
                                    String chunk = stripSourceCitations(pending.substring(0, cut));
                                    pending.delete(0, cut);
                                    if (!chunk.isEmpty()) {
                                        answer.append(chunk);
                                        if (!sendEvent(emitter, Map.of("type", "delta", "content", chunk))) {
                                            // 发送失败说明客户端已断开,通知上游停止继续生成
                                            cancelled.set(true);
                                        }
                                    }
                                }
                            }, cancelled::get);
                    // 生成结束后输出缓冲区剩余内容
                    if (!cancelled.get() && pending.length() > 0) {
                        String tail = stripSourceCitations(pending.toString());
                        pending.setLength(0);
                        if (!tail.isEmpty()) {
                            answer.append(tail);
                            sendEvent(emitter, Map.of("type", "delta", "content", tail));
                        }
                    }
                    if (!answer.isEmpty()) {
                        mode = "LLM";
                        status = "SUCCESS";
                    } else {
                        status = "FALLBACK";
                    }
                } catch (Exception e) {
                    log.warn("流式回答失败, 已降级为本地检索: {}", e.getMessage());
                    status = "FALLBACK";
                }
            } else {
                status = "LOCAL";
            }
            if (answer.isEmpty()) {
                if (cancelled.get()) {
                    // 用户已停止或连接已断开,不再降级生成,避免无意义的外部调用
                    return;
                }
                String local = localAnswer(question, sources, userContext);
                answer.append(local);
                sendEvent(emitter, Map.of("type", "delta", "content", local));
            }
            // 已生成的部分内容仍然落库,便于用户下次进入时看到中断前的回答
            AiChatMessage assistant = saveMessage(userId, session.getId(), "ASSISTANT", answer.toString(), mode,
                    JsonUtils.write(responseSources), elapsedMillis(startedAt),
                    estimateTokens(question) + estimateTokens(answer.toString()), status);
            sessionRepository.touch(session.getId());
            if (!cancelled.get()) {
                sendEvent(emitter, Map.of("type", "done", "messageId", assistant.getId(), "mode", mode));
                emitter.complete();
            }
        } catch (BusinessException e) {
            sendEvent(emitter, Map.of("type", "error", "message", e.getMessage()));
            emitter.complete();
        } catch (Exception e) {
            log.warn("AI 流式对话异常: {}", e.getMessage());
            sendEvent(emitter, Map.of("type", "error", "message", "AI 服务暂时不可用，请稍后重试"));
            emitter.complete();
        }
    }

    /** 发送 SSE 事件;返回是否发送成功,客户端断开时静默失败 */
    private boolean sendEvent(SseEmitter emitter, Map<String, Object> payload) {
        try {
            emitter.send(SseEmitter.event().data(payload, MediaType.APPLICATION_JSON));
            return true;
        } catch (Exception e) {
            log.debug("SSE 事件发送失败(可能已断开): {}", e.getMessage());
            return false;
        }
    }

    @Override
    public List<AiChatMessageView> messages(Long userId, Long sessionId, Integer limit) {
        int size = limit == null || limit < 1 ? 40 : Math.min(limit, 100);
        List<AiChatMessage> messages = new ArrayList<>(sessionId == null
                ? messageRepository.findRecent(userId, size)
                : messageRepository.findRecentBySession(userId, sessionId, size));
        messages.sort(Comparator.comparing(AiChatMessage::getId));
        return messages.stream().map(this::toView).toList();
    }

    @Override
    public List<AiSessionView> sessions(Long userId) {
        return sessionRepository.listByUser(userId);
    }

    @Override
    @Transactional
    public void deleteSession(Long userId, Long sessionId) {
        if (sessionId == null) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "会话 id 不能为空");
        }
        if (sessionRepository.findByIdAndUser(sessionId, userId) == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "会话不存在或已被删除");
        }
        messageRepository.deleteBySession(userId, sessionId);
        sessionRepository.deleteByIdAndUser(sessionId, userId);
    }

    @Override
    @Transactional
    public void feedback(Long userId, Long messageId, Integer feedback) {
        if (messageId == null) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "消息 id 不能为空");
        }
        int value = feedback == null ? 0 : feedback;
        if (value != 1 && value != -1 && value != 0) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "反馈值仅支持 1(有帮助)、-1(不准确)、0(取消)");
        }
        AiChatMessage message = messageRepository.findByIdAndUser(messageId, userId);
        if (message == null || !"ASSISTANT".equalsIgnoreCase(message.getRole())) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "回答消息不存在");
        }
        messageRepository.updateFeedback(messageId, userId, value);
    }

    @Override
    @Transactional
    public void clear(Long userId) {
        messageRepository.deleteByUser(userId);
        sessionRepository.deleteByUser(userId);
    }

    @Override
    public void deleteMessage(Long userId, Long messageId) {
        if (messageId == null) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "消息 id 不能为空");
        }
        if (messageRepository.deleteByIdAndUser(messageId, userId) == 0) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "消息不存在或已被删除");
        }
    }

    @Override
    public AiQualityView quality() {
        long answered = messageRepository.countAnswers();
        long rated = messageRepository.countRated();
        long positive = messageRepository.countPositive();
        long negative = messageRepository.countNegative();
        double rate = rated == 0 ? 0 : Math.round(positive * 1000.0 / rated) / 10.0;
        List<AiQualityView.AiFeedbackItem> items = new ArrayList<>();
        for (AiFeedbackRow row : messageRepository.findNegativeFeedback()) {
            List<AiSourceView> sources = row.getSources() == null ? null
                    : JsonUtils.read(row.getSources(), new TypeReference<List<AiSourceView>>() {
                    });
            items.add(new AiQualityView.AiFeedbackItem(row.getId(), row.getQuestion(), row.getAnswer(),
                    row.getUserName(), row.getMode(), sources == null ? List.of() : sources,
                    row.getCreateTime()));
        }
        return new AiQualityView(answered, rated, positive, negative, rate, items);
    }

    /** 取最近若干轮对话作为大模型上下文,按时间正序,单条截断避免超长 */
    private List<AiClient.ChatTurn> recentTurns(Long userId, Long sessionId) {
        List<AiChatMessage> recent = messageRepository.findRecentBySession(userId, sessionId, HISTORY_TURNS);
        List<AiClient.ChatTurn> turns = new ArrayList<>();
        for (int i = recent.size() - 1; i >= 0; i--) {
            AiChatMessage message = recent.get(i);
            if (message.getContent() == null || message.getContent().isBlank()) {
                continue;
            }
            String role = "USER".equalsIgnoreCase(message.getRole()) ? "user" : "assistant";
            turns.add(new AiClient.ChatTurn(role,
                    stripSourceCitations(truncate(message.getContent(), HISTORY_CONTENT_LIMIT))));
        }
        return turns;
    }

    private String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }

    /** 剔除大模型回答中的“依据片段N”等来源标注 */
    private String stripSourceCitations(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String cleaned = SOURCE_CITATION.matcher(text).replaceAll("");
        cleaned = cleaned.replaceAll("([，,、])\\s*([。.!！?？])", "$2");
        return cleaned.replaceAll("[ \\t]{2,}", " ");
    }

    // ---------- 检索 ----------

    private List<AiSourceView> retrieve(String question, int topK) {
        List<KnowledgeChunkCache.CachedChunk> chunks = chunkCache.chunks();
        if (chunks.isEmpty()) {
            return List.of();
        }
        // 阈值与单文档片段上限均可在管理后台配置,每次检索实时读取
        double keywordThreshold = aiConfigService.keywordThreshold();
        double hybridThreshold = aiConfigService.hybridThreshold();
        int maxChunksPerDocument = aiConfigService.maxChunksPerDocument();
        float[] queryVector = null;
        if (aiClient.embeddingConfigured()) {
            List<float[]> vectors = aiClient.embed(List.of(question));
            if (vectors != null && !vectors.isEmpty()) {
                queryVector = vectors.get(0);
            }
        }
        List<Scored> scored = new ArrayList<>();
        for (KnowledgeChunkCache.CachedChunk chunk : chunks) {
            double keyword = keywordScore(question, chunk.content(), chunk.title());
            double score;
            if (queryVector != null) {
                float[] vector = chunk.vector();
                score = vector == null ? keyword
                        : 0.7 * VectorUtils.cosine(queryVector, vector) + 0.3 * keyword;
                if (score < hybridThreshold) {
                    continue;
                }
            } else {
                score = keyword;
                if (score < keywordThreshold) {
                    continue;
                }
            }
            scored.add(new Scored(chunk, score));
        }
        scored.sort(Comparator.comparingDouble(Scored::score).reversed());

        List<AiSourceView> result = new ArrayList<>();
        Map<Long, Integer> perDocument = new HashMap<>();
        for (Scored item : scored) {
            if (result.size() >= topK) {
                break;
            }
            Long documentId = item.chunk().documentId();
            int used = perDocument.getOrDefault(documentId, 0);
            if (used >= maxChunksPerDocument) {
                continue;
            }
            perDocument.put(documentId, used + 1);
            result.add(new AiSourceView(item.chunk().id(), documentId, item.chunk().title(),
                    item.chunk().seqNo(), snippet(item.chunk().content(), 400), round(item.score())));
        }
        return result;
    }

    private double keywordScore(String question, String content, String title) {
        Set<String> query = bigrams(question);
        if (query.isEmpty()) {
            return 0;
        }
        Set<String> document = bigrams(content);
        int matched = 0;
        for (String gram : query) {
            if (document.contains(gram)) {
                matched++;
            }
        }
        double score = matched / (double) query.size();
        String documentTitle = title == null ? "" : title;
        if (!documentTitle.isEmpty() && (documentTitle.contains(question) || question.contains(documentTitle))) {
            score += 0.2;
        } else {
            for (String gram : query) {
                if (documentTitle.contains(gram)) {
                    score += 0.05;
                    break;
                }
            }
        }
        return score;
    }

    /** 中文按二元组切分,英文/数字按相邻字符组合同样处理 */
    private Set<String> bigrams(String text) {
        Set<String> grams = new HashSet<>();
        if (text == null) {
            return grams;
        }
        String normalized = text.toLowerCase(Locale.ROOT)
                .replaceAll("[\\s\\p{Punct}，。！？；：、（）《》“”‘’…—·]+", "");
        for (int i = 0; i + 1 < normalized.length(); i++) {
            grams.add(normalized.substring(i, i + 2));
        }
        if (normalized.length() == 1) {
            grams.add(normalized);
        }
        return grams;
    }

    // ---------- 回答组织 ----------

    /** 个人数据类问题:优先用实时业务数据回答 */
    private boolean isPersonalQuestion(String question) {
        if (question.matches(".*(我的(团队|项目|任务|申请|邀请|成果|测评|成绩|通知|消息|志愿|待办)"
                + "|我有(哪些|多少|没有|什么)|我还(有|没)|我负责|我加入|我参与|我创建|我指导).*")) {
            return true;
        }
        // “我提交/上传的成果”“我的测评成绩”“我报的志愿”等口语化问法
        return question.contains("我") && question.matches(".*(我的|我有|我提交|我上传|我报|我填|我完成|我参加).*(成果|测评|成绩|通知|志愿).*");
    }

    /** 汇总当前用户的团队、项目、任务、申请、邀请,作为大模型与本地回答的个人数据上下文 */
    private String buildUserContext(Long userId) {
        try {
            StringBuilder builder = new StringBuilder();
            List<Map<String, Object>> users = jdbc.queryForList(
                    "SELECT real_name, role FROM `user` WHERE id = ?", userId);
            if (!users.isEmpty()) {
                builder.append("姓名：").append(users.get(0).get("real_name"))
                        .append("；角色：").append(roleLabel(String.valueOf(users.get(0).get("role")))).append("\n");
            }

            List<String> joined = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT t.name, tm.role FROM team_member tm JOIN team t ON t.id = tm.team_id " +
                            "WHERE tm.user_id = ? AND t.status <> 'CLOSED' ORDER BY t.id", userId)) {
                joined.add(row.get("name") + "（" + ("LEADER".equals(String.valueOf(row.get("role"))) ? "队长" : "成员") + "）");
            }
            appendSection(builder, "我加入的团队", joined);

            List<String> led = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT name FROM team WHERE leader_id = ? AND status <> 'CLOSED' ORDER BY id", userId)) {
                led.add(String.valueOf(row.get("name")));
            }
            appendSection(builder, "我负责的团队", led);

            List<String> projects = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT DISTINCT p.id, p.name, p.status FROM project p " +
                            "LEFT JOIN team_member tm ON tm.team_id = p.team_id " +
                            "WHERE p.creator_id = ? OR tm.user_id = ? ORDER BY p.id LIMIT 5", userId, userId)) {
                projects.add(row.get("name") + "（" + projectStatusLabel(String.valueOf(row.get("status"))) + "）");
            }
            appendSection(builder, "我参与的项目", projects);

            List<String> tasks = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT title, status, deadline FROM task WHERE assignee_id = ? " +
                            "AND status NOT IN ('DONE', 'COMPLETED') ORDER BY (deadline IS NULL), deadline LIMIT 5", userId)) {
                String deadline = "无截止";
                Object value = row.get("deadline");
                if (value instanceof java.sql.Timestamp timestamp) {
                    deadline = timestamp.toLocalDateTime().toLocalDate()
                            + (timestamp.toLocalDateTime().isBefore(LocalDateTime.now()) ? "，已逾期" : "");
                }
                tasks.add(row.get("title") + "（" + taskStatusLabel(String.valueOf(row.get("status"))) + "，" + deadline + "）");
            }
            appendSection(builder, "我的未完成任务", tasks);

            List<String> applications = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT r.position_name, t.name AS team_name, a.status FROM application a " +
                            "JOIN recruitment r ON r.id = a.recruitment_id JOIN team t ON t.id = a.team_id " +
                            "WHERE a.user_id = ? AND a.status IN ('PENDING', 'WAITLIST') ORDER BY a.id DESC LIMIT 5", userId)) {
                applications.add(row.get("position_name") + " · " + row.get("team_name")
                        + "（" + applicationStatusLabel(String.valueOf(row.get("status"))) + "）");
            }
            appendSection(builder, "我的待处理申请", applications);

            List<String> invitations = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT t.name FROM invitation i JOIN team t ON t.id = i.team_id " +
                            "WHERE i.user_id = ? AND i.status = 'PENDING' ORDER BY i.id DESC LIMIT 5", userId)) {
                invitations.add(String.valueOf(row.get("name")));
            }
            appendSection(builder, "我的待处理邀请", invitations);

            List<String> achievements = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT DISTINCT a.id, a.name, a.category, a.status FROM achievement a " +
                            "LEFT JOIN achievement_contributor c ON c.achievement_id = a.id " +
                            "WHERE a.uploader_id = ? OR c.user_id = ? " +
                            "ORDER BY a.id DESC LIMIT 5", userId, userId)) {
                achievements.add(row.get("name") + "（" + achievementCategoryLabel(String.valueOf(row.get("category")))
                        + "，" + achievementStatusLabel(String.valueOf(row.get("status"))) + "）");
            }
            appendSection(builder, "我的成果", achievements);

            List<String> assessments = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT a.score, a.correct_count, a.total_questions, r.position_name, t.name AS team_name " +
                            "FROM assessment a JOIN recruitment r ON r.id = a.recruitment_id " +
                            "LEFT JOIN team t ON t.id = r.team_id " +
                            "WHERE a.user_id = ? AND a.status = 'SUBMITTED' ORDER BY a.id DESC LIMIT 5", userId)) {
                Object scoreValue = row.get("score");
                String score = scoreValue == null ? "未出分"
                        : new java.math.BigDecimal(scoreValue.toString()).stripTrailingZeros().toPlainString();
                String position = String.valueOf(row.get("position_name"));
                Object teamName = row.get("team_name");
                assessments.add((teamName == null ? position : position + " · " + teamName)
                        + "（得分 " + score + "，" + row.get("correct_count") + "/" + row.get("total_questions") + " 题）");
            }
            appendSection(builder, "我的测评", assessments);

            List<String> notices = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT title, type FROM notification WHERE user_id = ? AND is_read = 0 " +
                            "ORDER BY id DESC LIMIT 5", userId)) {
                notices.add(row.get("title") + "（" + notificationTypeLabel(String.valueOf(row.get("type"))) + "）");
            }
            appendSection(builder, "我的未读通知", notices);

            List<String> preferences = new ArrayList<>();
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT m.rank_no, r.position_name, t.name AS team_name FROM match_preference m " +
                            "JOIN recruitment r ON r.id = m.recruitment_id " +
                            "LEFT JOIN team t ON t.id = r.team_id " +
                            "WHERE m.user_id = ? ORDER BY m.rank_no, m.id LIMIT 5", userId)) {
                Object teamName = row.get("team_name");
                preferences.add("第" + row.get("rank_no") + "志愿：" + row.get("position_name")
                        + (teamName == null ? "" : " · " + teamName));
            }
            appendSection(builder, "我的志愿", preferences);
            return builder.toString().trim();
        } catch (Exception e) {
            log.warn("构建用户数据上下文失败: {}", e.getMessage());
            return "";
        }
    }

    private void appendSection(StringBuilder builder, String label, List<String> items) {
        builder.append(label).append("：");
        builder.append(items.isEmpty() ? "暂无" : String.join("；", items));
        builder.append("\n");
    }

    private String roleLabel(String role) {
        return switch (role) {
            case "TEACHER" -> "教师";
            case "ADMIN" -> "管理员";
            default -> "学生";
        };
    }

    private String projectStatusLabel(String status) {
        return switch (status) {
            case "COMPLETED" -> "已完成";
            case "IN_PROGRESS" -> "进行中";
            default -> "筹备中";
        };
    }

    private String taskStatusLabel(String status) {
        return switch (status) {
            case "IN_PROGRESS" -> "进行中";
            case "DONE", "COMPLETED" -> "已完成";
            default -> "待开始";
        };
    }

    private String applicationStatusLabel(String status) {
        return "WAITLIST".equals(status) ? "候补中" : "待审核";
    }

    private String achievementCategoryLabel(String category) {
        return switch (category) {
            case "CODE" -> "源码";
            case "DATA" -> "数据";
            case "AWARD" -> "获奖证明";
            case "TEMPLATE" -> "模板";
            case "OTHER" -> "其他";
            default -> "文档";
        };
    }

    private String achievementStatusLabel(String status) {
        return switch (status) {
            case "APPROVED" -> "已通过";
            case "REJECTED" -> "已驳回";
            default -> "待审核";
        };
    }

    private String notificationTypeLabel(String type) {
        return switch (type) {
            case "APPLICATION" -> "申请";
            case "TEAM" -> "团队";
            case "PROJECT" -> "项目";
            case "INVITATION" -> "邀请";
            case "FEEDBACK" -> "教师反馈";
            case "RECRUITMENT" -> "招募";
            case "ACHIEVEMENT" -> "成果";
            case "AUDIT" -> "审核";
            default -> "系统";
        };
    }

    private String buildPrompt(String question, List<AiSourceView> sources, String userContext) {
        StringBuilder builder = new StringBuilder("用户问题：").append(question).append("\n\n");
        builder.append("《当前用户数据》\n")
                .append(userContext == null || userContext.isBlank() ? "暂无\n" : userContext)
                .append("\n");
        if (sources.isEmpty()) {
            builder.append("知识库资料：无\n");
        } else {
            builder.append("知识库资料：\n");
            for (AiSourceView source : sources) {
                builder.append("《").append(source.title()).append("》\n")
                        .append(source.snippet()).append("\n\n");
            }
        }
        builder.append("请结合《当前用户数据》回答个人问题，以知识库资料回答平台规则问题；" +
                "逐条核对结论是否有数据或原文支撑，找不到支撑的结论不要输出。");
        return builder.toString();
    }

    private String localAnswer(String question, List<AiSourceView> sources, String userContext) {
        if (isPersonalQuestion(question) && userContext != null && !userContext.isBlank()) {
            return "根据你的平台数据：\n\n" + focusUserContext(question, userContext)
                    + "\n以上数据来自平台实时记录；如需规则说明，可以继续问“如何申请加入团队”等问题。";
        }
        if (sources.isEmpty()) {
            return "知识库中暂未找到与「" + question + "」直接相关的内容。\n\n"
                    + "你可以：\n"
                    + "1. 换一个更具体的关键词，例如“申请加入团队的条件”“竞赛报名截止规则”；\n"
                    + "2. 请管理员在「管理后台 → 知识库」补充相关文档；\n"
                    + "3. 使用「同步平台数据」把竞赛与已通过成果纳入知识库后重试。";
        }
        StringBuilder builder = new StringBuilder("根据平台知识库，为你检索到以下相关内容：\n\n");
        int index = 1;
        for (AiSourceView source : sources) {
            builder.append(index++).append(". 《").append(source.title()).append("》");
            if (source.seqNo() != null) {
                builder.append(" · 片段 ").append(source.seqNo() + 1);
            }
            builder.append('\n').append("   ").append(snippet(source.snippet(), 180)).append("\n\n");
        }
        builder.append("以上内容由本地知识库检索生成，可在「管理后台 → 知识库」继续完善。");
        return builder.toString();
    }

    /** 本地模式:按问题涉及的主题裁剪个人数据,避免每次都输出全部摘要 */
    private String focusUserContext(String question, String userContext) {
        List<String> topics = new ArrayList<>();
        if (question.contains("团队")) {
            topics.add("团队");
        }
        if (question.contains("项目")) {
            topics.add("项目");
        }
        if (question.contains("任务") || question.contains("待办")) {
            topics.add("任务");
        }
        if (question.contains("申请")) {
            topics.add("申请");
        }
        if (question.contains("邀请")) {
            topics.add("邀请");
        }
        if (question.contains("成果")) {
            topics.add("成果");
        }
        if (question.contains("测评") || question.contains("成绩")) {
            topics.add("测评");
        }
        if (question.contains("通知") || question.contains("消息")) {
            topics.add("通知");
        }
        if (question.contains("志愿")) {
            topics.add("志愿");
        }
        if (topics.isEmpty()) {
            return userContext;
        }
        List<String> lines = new ArrayList<>();
        for (String line : userContext.split("\n")) {
            int index = line.indexOf('：');
            String label = index > 0 ? line.substring(0, index) : line;
            for (String topic : topics) {
                if (label.contains(topic)) {
                    lines.add(line);
                    break;
                }
            }
        }
        return lines.isEmpty() ? userContext : String.join("\n", lines);
    }

    private String snippet(String text, int max) {
        String normalized = text == null ? "" : text.replaceAll("\\s+", " ").trim();
        return normalized.length() <= max ? normalized : normalized.substring(0, max) + "…";
    }

    private double round(double value) {
        return Math.round(value * 1000) / 1000.0;
    }

    // ---------- 持久化 ----------

    /** 解析会话:指定 sessionId 时校验归属,否则按首条提问创建新会话 */
    private AiChatSession resolveSession(Long userId, Long sessionId, String question) {
        if (sessionId != null) {
            AiChatSession session = sessionRepository.findByIdAndUser(sessionId, userId);
            if (session == null) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "会话不存在或已被删除");
            }
            return session;
        }
        AiChatSession session = new AiChatSession();
        session.setUserId(userId);
        session.setTitle(question.length() > 30 ? question.substring(0, 30) + "…" : question);
        sessionRepository.insert(session);
        return session;
    }

    private AiChatMessage saveMessage(Long userId, Long sessionId, String role, String content,
                                      String mode, String sources) {
        return saveMessage(userId, sessionId, role, content, mode, sources, null, null, null);
    }

    private AiChatMessage saveMessage(Long userId, Long sessionId, String role, String content,
                                      String mode, String sources, Integer latencyMs, Integer tokenCount,
                                      String status) {
        AiChatMessage message = new AiChatMessage();
        message.setUserId(userId);
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setMode(mode);
        message.setSources(sources);
        message.setLatencyMs(latencyMs);
        message.setTokenCount(tokenCount);
        message.setStatus(status);
        messageRepository.insert(message);
        return message;
    }

    /** 从计时起点到当前的毫秒数,用于记录一次回答的处理耗时 */
    private int elapsedMillis(long startedAt) {
        return (int) Math.min(Integer.MAX_VALUE, (System.nanoTime() - startedAt) / 1_000_000);
    }

    /** 粗略估算 Token:中文约 1.5 字/Tokens,其它字符约 4 字符/Token */
    private int estimateTokens(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        int cjk = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u4E00' && c <= '\u9FFF') {
                cjk++;
            }
        }
        int other = text.length() - cjk;
        return (int) Math.ceil(cjk / 1.5 + other / 4.0);
    }

    private AiChatMessageView toView(AiChatMessage message) {
        List<AiSourceView> sources = JsonUtils.read(message.getSources(),
                new TypeReference<List<AiSourceView>>() {
                });
        String content = "ASSISTANT".equalsIgnoreCase(message.getRole())
                ? stripSourceCitations(message.getContent()) : message.getContent();
        return new AiChatMessageView(message.getId(), message.getRole(), content,
                message.getMode(), message.getFeedback() == null ? 0 : message.getFeedback(),
                sources == null ? List.of() : sources, message.getCreateTime());
    }

    private record Scored(KnowledgeChunkCache.CachedChunk chunk, double score) {
    }
}
