-- =====================================================
-- 双向组队平台 建表脚本(兼容 MySQL 8.0 与 H2 MySQL 模式)
-- 表结构依据《系统分析与设计报告》5.2 数据字典
-- =====================================================

-- 用户表
CREATE TABLE IF NOT EXISTS `user` (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    username    VARCHAR(50)  NOT NULL,
    password    VARCHAR(255) NOT NULL,
    real_name   VARCHAR(50)  NOT NULL,
    student_no  VARCHAR(20),
    college     VARCHAR(100),
    grade       INT,
    role        VARCHAR(20)  NOT NULL,
    email       VARCHAR(100),
    phone       VARCHAR(20),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_username UNIQUE (username),
    CONSTRAINT uk_student_no UNIQUE (student_no),
    CONSTRAINT uk_email UNIQUE (email)
);

-- 能力档案表
CREATE TABLE IF NOT EXISTS ability_profile (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id      BIGINT NOT NULL,
    self_intro   TEXT,
    project_exp  TEXT,
    award_record TEXT,
    weekly_hours INT DEFAULT 0,
    create_time  DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time  DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_profile_user UNIQUE (user_id)
);

-- 技能标签表
CREATE TABLE IF NOT EXISTS skill_tag (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    tag_name    VARCHAR(50) NOT NULL,
    category    VARCHAR(50),
    description VARCHAR(255),
    CONSTRAINT uk_tag_name UNIQUE (tag_name)
);

-- 用户技能标签关联表
CREATE TABLE IF NOT EXISTS user_skill_tag (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    tag_id      BIGINT NOT NULL,
    -- 熟练度 1-5,作为匹配算法的加权输入(报告 6.3 技能关联表)
    proficiency INT NOT NULL DEFAULT 3,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_tag UNIQUE (user_id, tag_id)
);

-- 竞赛信息表
CREATE TABLE IF NOT EXISTS competition (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    name           VARCHAR(200) NOT NULL,
    season         VARCHAR(30),
    description    TEXT,
    category       VARCHAR(50),
    sign_up_start  DATETIME,
    sign_up_end    DATETIME,
    max_team_size  INT DEFAULT 5,
    status         VARCHAR(20) DEFAULT 'PUBLISHED',
    create_time    DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- 团队表
CREATE TABLE IF NOT EXISTS team (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    name           VARCHAR(100) NOT NULL,
    type           VARCHAR(20)  NOT NULL,
    leader_id      BIGINT NOT NULL,
    competition_id BIGINT,
    project_id     BIGINT,
    teacher_id     BIGINT,
    current_size   INT DEFAULT 1,
    max_size       INT DEFAULT 5,
    status         VARCHAR(20) DEFAULT 'RECRUITING',
    description    TEXT,
    create_time    DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_team_competition_status (competition_id, status),
    INDEX idx_team_status (status)
);

-- 团队成员表
CREATE TABLE IF NOT EXISTS team_member (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    team_id   BIGINT NOT NULL,
    user_id   BIGINT NOT NULL,
    role      VARCHAR(20) DEFAULT 'MEMBER',
    join_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_team_user UNIQUE (team_id, user_id),
    INDEX idx_team_member_user (user_id)
);

-- 招募岗位表
CREATE TABLE IF NOT EXISTS recruitment (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    team_id            BIGINT NOT NULL,
    competition_id     BIGINT,
    position_name      VARCHAR(50) NOT NULL,
    skill_requirements TEXT,
    job_description    TEXT,
    needed_number      INT DEFAULT 1,
    current_number     INT DEFAULT 0,
    status             VARCHAR(20) DEFAULT 'OPEN',
    assessment_mode    VARCHAR(20) DEFAULT 'REQUIRED',
    publish_time       DATETIME DEFAULT CURRENT_TIMESTAMP,
    deadline           DATETIME,
    notify_time        DATETIME,
    INDEX idx_recruitment_team (team_id),
    INDEX idx_recruitment_status (status),
    INDEX idx_recruitment_competition (competition_id)
);

-- 入队申请表
CREATE TABLE IF NOT EXISTS application (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    recruitment_id BIGINT NOT NULL,
    user_id        BIGINT NOT NULL,
    team_id        BIGINT NOT NULL,
    self_intro      TEXT,
    portfolio_url   VARCHAR(500),
    attachment_name VARCHAR(255),
    attachment_path VARCHAR(500),
    status          VARCHAR(20) DEFAULT 'PENDING',
    reject_reason   VARCHAR(255),
    apply_time      DATETIME DEFAULT CURRENT_TIMESTAMP,
    handle_time     DATETIME,
    INDEX idx_application_team_status (team_id, status),
    INDEX idx_application_user_status (user_id, status),
    INDEX idx_application_recruitment (recruitment_id)
);

-- 技能测评题库(按技能标签分组,单选题)
CREATE TABLE IF NOT EXISTS skill_question (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    tag_id         BIGINT,
    recruitment_id BIGINT,
    question_type  VARCHAR(20) DEFAULT 'CHOICE',
    question       VARCHAR(500) NOT NULL,
    option_a       VARCHAR(255),
    option_b       VARCHAR(255),
    option_c       VARCHAR(255),
    option_d       VARCHAR(255),
    correct_option VARCHAR(2),
    difficulty     INT DEFAULT 1,
    explanation    VARCHAR(500),
    INDEX idx_skill_question_recruitment (recruitment_id)
);

-- 能力测评记录(限时测评,自动判分)
CREATE TABLE IF NOT EXISTS assessment (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    recruitment_id  BIGINT NOT NULL,
    question_ids    VARCHAR(500),
    total_questions INT DEFAULT 0,
    correct_count   INT DEFAULT 0,
    score           DECIMAL(5, 2),
    status          VARCHAR(20) DEFAULT 'IN_PROGRESS',
    start_time      DATETIME DEFAULT CURRENT_TIMESTAMP,
    submit_time     DATETIME,
    INDEX idx_assessment_user_recruitment (user_id, recruitment_id)
);

-- 测评作答明细
CREATE TABLE IF NOT EXISTS assessment_answer (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    assessment_id BIGINT NOT NULL,
    question_id   BIGINT NOT NULL,
    chosen_option VARCHAR(1000),
    correct       TINYINT DEFAULT 0,
    CONSTRAINT uk_assessment_question UNIQUE (assessment_id, question_id)
);

-- 学生双向志愿(按 rank 排序,数值越小越优先)
CREATE TABLE IF NOT EXISTS match_preference (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT NOT NULL,
    recruitment_id BIGINT NOT NULL,
    rank_no        INT NOT NULL DEFAULT 1,
    create_time    DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_pref_user_recruitment UNIQUE (user_id, recruitment_id)
);

-- 入队邀请表
CREATE TABLE IF NOT EXISTS invitation (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    team_id        BIGINT NOT NULL,
    user_id        BIGINT NOT NULL,
    recruitment_id BIGINT,
    message        VARCHAR(500),
    status         VARCHAR(20) DEFAULT 'PENDING',
    expire_time    DATETIME,
    invite_time    DATETIME DEFAULT CURRENT_TIMESTAMP,
    response_time  DATETIME
);

-- 项目表
CREATE TABLE IF NOT EXISTS project (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name           VARCHAR(200) NOT NULL,
    type           VARCHAR(20) NOT NULL,
    competition_id BIGINT,
    description    TEXT,
    start_date     DATE,
    end_date       DATE,
    status         VARCHAR(20) DEFAULT 'PLANNING',
    creator_id     BIGINT NOT NULL,
    team_id     BIGINT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- 里程碑表
CREATE TABLE IF NOT EXISTS milestone (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    project_id  BIGINT NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description TEXT,
    deadline    DATETIME NOT NULL,
    status      VARCHAR(20) DEFAULT 'PENDING',
    order_num   INT DEFAULT 0
);

-- 任务表
CREATE TABLE IF NOT EXISTS task (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    project_id    BIGINT NOT NULL,
    milestone_id  BIGINT,
    assignee_id   BIGINT,
    depend_on_id  BIGINT,
    title         VARCHAR(200) NOT NULL,
    description   TEXT,
    outcome       TEXT,
    status        VARCHAR(20) DEFAULT 'TODO',
    priority      INT DEFAULT 2,
    deadline      DATETIME,
    start_time    DATETIME,
    complete_time DATETIME
);

-- 项目周报(成员按周提交 → 队长汇总 → 教师批阅)
CREATE TABLE IF NOT EXISTS project_weekly_report (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    project_id     BIGINT NOT NULL,
    user_id        BIGINT NOT NULL,
    report_type    VARCHAR(20) DEFAULT 'MEMBER',
    week_start     DATE NOT NULL,
    week_end       DATE NOT NULL,
    content        TEXT,
    plan_next      TEXT,
    issues         TEXT,
    status         VARCHAR(20) DEFAULT 'SUBMITTED',
    review_comment TEXT,
    review_score   INT,
    reviewer_id    BIGINT,
    review_time    DATETIME,
    create_time    DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time    DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_weekly_project_user_week_type UNIQUE (project_id, user_id, week_start, report_type),
    INDEX idx_weekly_project_week (project_id, week_start)
);

-- 通知消息表
CREATE TABLE IF NOT EXISTS notification (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    type        VARCHAR(30),
    title       VARCHAR(200),
    content     VARCHAR(1000),
    is_read     TINYINT DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- 项目团队群聊消息(团队成员均可发言)
CREATE TABLE IF NOT EXISTS team_chat_message (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    team_id     BIGINT NOT NULL,
    user_id     BIGINT NOT NULL,
    content     VARCHAR(1000) NOT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- 候选人沟通会话(学生与团队负责人就某个招募岗位的沟通记录)
CREATE TABLE IF NOT EXISTS recruitment_chat (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    recruitment_id BIGINT NOT NULL,
    team_id        BIGINT NOT NULL,
    student_id     BIGINT NOT NULL,
    leader_id      BIGINT NOT NULL,
    last_message   VARCHAR(500),
    last_time      DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_recruitment_student UNIQUE (recruitment_id, student_id),
    INDEX idx_chat_student (student_id),
    INDEX idx_chat_leader (leader_id),
    INDEX idx_chat_team (team_id)
);

-- 候选人沟通消息
CREATE TABLE IF NOT EXISTS recruitment_chat_message (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    chat_id    BIGINT NOT NULL,
    sender_id  BIGINT NOT NULL,
    content    VARCHAR(1000) NOT NULL,
    is_read    TINYINT DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_chat_msg_chat (chat_id)
);

-- 私聊会话(任意两名用户之间的一对一沟通,不受招募岗位约束)
CREATE TABLE IF NOT EXISTS direct_chat (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_a_id    BIGINT NOT NULL,
    user_b_id    BIGINT NOT NULL,
    scope        VARCHAR(20) NOT NULL DEFAULT 'OTHER',
    last_message VARCHAR(500),
    last_time    DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_direct_pair UNIQUE (user_a_id, user_b_id),
    INDEX idx_direct_user_a (user_a_id),
    INDEX idx_direct_user_b (user_b_id)
);

-- 私聊消息
CREATE TABLE IF NOT EXISTS direct_chat_message (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    chat_id    BIGINT NOT NULL,
    sender_id  BIGINT NOT NULL,
    content    VARCHAR(1000) NOT NULL,
    is_read    TINYINT DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_direct_msg_chat (chat_id)
);

-- 聊天互动请求(视频面试 / 语音通话 / 屏幕共享 / 预约面试)
CREATE TABLE IF NOT EXISTS chat_interaction (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    chat_id      BIGINT NOT NULL,
    chat_kind    VARCHAR(20) NOT NULL DEFAULT 'DIRECT',
    initiator_id BIGINT NOT NULL,
    peer_id      BIGINT NOT NULL,
    type         VARCHAR(20) NOT NULL,
    title        VARCHAR(120),
    status       VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    schedule_at  DATETIME,
    create_time  DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_interaction_chat (chat_id),
    INDEX idx_interaction_peer (peer_id),
    INDEX idx_interaction_initiator (initiator_id)
);

-- 教师反馈表(指导教师对项目过程给出的评价与建议)
CREATE TABLE IF NOT EXISTS teacher_feedback (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    project_id  BIGINT NOT NULL,
    teacher_id  BIGINT NOT NULL,
    score       INT DEFAULT 3,
    content     TEXT,
    suggestion TEXT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- 成果表(项目产出物:文档、源码、数据、获奖证明等)
CREATE TABLE IF NOT EXISTS achievement (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    project_id     BIGINT,
    team_id        BIGINT,
    competition_id BIGINT,
    milestone_id   BIGINT,
    uploader_id    BIGINT NOT NULL,
    name           VARCHAR(200) NOT NULL,
    category       VARCHAR(30) DEFAULT 'DOCUMENT',
    description    TEXT,
    award_level    VARCHAR(30),
    award_name     VARCHAR(200),
    certificate_no VARCHAR(100),
    award_date     DATE,
    file_name      VARCHAR(255),
    file_path      VARCHAR(500),
    file_size      BIGINT DEFAULT 0,
    download_count INT DEFAULT 0,
    status         VARCHAR(20) DEFAULT 'PENDING',
    review_note    VARCHAR(500),
    reviewer_id    BIGINT,
    review_time    DATETIME,
    create_time    DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- 成果贡献人(记录每项成果的参与成员与实际贡献)
CREATE TABLE IF NOT EXISTS achievement_contributor (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    achievement_id BIGINT NOT NULL,
    user_id        BIGINT NOT NULL,
    contribution   VARCHAR(200),
    INDEX idx_contributor_achievement (achievement_id),
    INDEX idx_contributor_user (user_id)
);

-- 平台统计报表快照表
CREATE TABLE IF NOT EXISTS platform_report (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    dimension   VARCHAR(30) NOT NULL,
    period      VARCHAR(20) NOT NULL,
    content     TEXT NOT NULL,
    creator_id  BIGINT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- 内容举报与审核表(用户举报 → 管理员处理)
CREATE TABLE IF NOT EXISTS content_report (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    target_type VARCHAR(30) NOT NULL,
    target_id   BIGINT NOT NULL,
    target_name VARCHAR(200),
    reason      VARCHAR(50),
    detail      TEXT,
    reporter_id BIGINT NOT NULL,
    status      VARCHAR(20) DEFAULT 'PENDING',
    handle_note VARCHAR(500),
    auditor_id  BIGINT,
    handle_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- 平台业务规则配置(综合分权重、测评门槛、候补与占坑限制等)
CREATE TABLE IF NOT EXISTS system_config (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    config_key   VARCHAR(80) NOT NULL,
    config_value VARCHAR(200),
    description  VARCHAR(255),
    update_time  DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_config_key UNIQUE (config_key)
);

-- 队长转让请求(需接任成员确认后生效)
CREATE TABLE IF NOT EXISTS leadership_transfer (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    team_id      BIGINT NOT NULL,
    from_user_id BIGINT NOT NULL,
    to_user_id   BIGINT NOT NULL,
    status       VARCHAR(20) DEFAULT 'PENDING',
    create_time  DATETIME DEFAULT CURRENT_TIMESTAMP,
    handle_time  DATETIME,
    INDEX idx_transfer_team_status (team_id, status),
    INDEX idx_transfer_to (to_user_id)
);

-- 后台敏感操作审计日志
CREATE TABLE IF NOT EXISTS operation_log (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    operator_id   BIGINT NOT NULL,
    operator_name VARCHAR(50),
    action        VARCHAR(50) NOT NULL,
    target_type   VARCHAR(30),
    target_id     BIGINT,
    detail        VARCHAR(500),
    create_time   DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_oplog_action (action),
    INDEX idx_oplog_operator (operator_id),
    INDEX idx_oplog_time (create_time)
);

-- 知识库文档(AI 助手的检索来源)
CREATE TABLE IF NOT EXISTS knowledge_document (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    title       VARCHAR(200) NOT NULL,
    category    VARCHAR(50),
    content     TEXT,
    source_type VARCHAR(30) DEFAULT 'MANUAL',
    source_id   BIGINT,
    uploader_id BIGINT,
    chunk_count INT DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_knowledge_doc_category (category),
    INDEX idx_knowledge_doc_source (source_type, source_id)
);

-- 知识库分块(embedding 为大模型向量 JSON,未配置时为空)
CREATE TABLE IF NOT EXISTS knowledge_chunk (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    document_id BIGINT NOT NULL,
    seq_no      INT NOT NULL,
    content     TEXT NOT NULL,
    embedding   TEXT,
    keywords    VARCHAR(500),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_knowledge_chunk_doc (document_id)
);

-- AI 对话记录(含来源片段与回答模式)
CREATE TABLE IF NOT EXISTS ai_chat_session (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    title       VARCHAR(200) NOT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ai_session_user (user_id, update_time)
);

CREATE TABLE IF NOT EXISTS ai_chat_message (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    session_id  BIGINT,
    role        VARCHAR(20) NOT NULL,
    content     TEXT NOT NULL,
    mode        VARCHAR(20),
    sources     TEXT,
    feedback    TINYINT DEFAULT 0,
    latency_ms  INT,
    token_count INT,
    status      VARCHAR(20),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ai_msg_user (user_id, id),
    INDEX idx_ai_msg_session (session_id, id),
    INDEX idx_ai_msg_time (create_time)
);

-- AI 限流计数(多实例共享,按窗口累加)
CREATE TABLE IF NOT EXISTS rate_limit_counter (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    limit_key    VARCHAR(120) NOT NULL,
    window_start DATETIME     NOT NULL,
    counter      INT          NOT NULL DEFAULT 0,
    update_time  DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_rate_limit_window UNIQUE (limit_key, window_start)
);

-- =====================================================
-- 索引设计(依据设计报告 5.3)
-- =====================================================
CREATE INDEX IF NOT EXISTS idx_user_role ON `user` (role);
CREATE INDEX IF NOT EXISTS idx_team_leader ON team (leader_id);
CREATE INDEX IF NOT EXISTS idx_team_competition ON team (competition_id);
CREATE INDEX IF NOT EXISTS idx_team_teacher ON team (teacher_id);
CREATE INDEX IF NOT EXISTS idx_team_status ON team (status);
CREATE INDEX IF NOT EXISTS idx_recruitment_team ON recruitment (team_id);
CREATE INDEX IF NOT EXISTS idx_recruitment_competition ON recruitment (competition_id);
CREATE INDEX IF NOT EXISTS idx_recruitment_status ON recruitment (status);
CREATE INDEX IF NOT EXISTS idx_application_user ON application (user_id);
CREATE INDEX IF NOT EXISTS idx_application_recruitment ON application (recruitment_id);
CREATE INDEX IF NOT EXISTS idx_application_status ON application (status);
CREATE INDEX IF NOT EXISTS idx_invitation_user ON invitation (user_id);
CREATE INDEX IF NOT EXISTS idx_project_team ON project (team_id);
CREATE INDEX IF NOT EXISTS idx_project_competition ON project (competition_id);
CREATE INDEX IF NOT EXISTS idx_project_status ON project (status);
CREATE INDEX IF NOT EXISTS idx_milestone_project ON milestone (project_id);
CREATE INDEX IF NOT EXISTS idx_task_project ON task (project_id);
CREATE INDEX IF NOT EXISTS idx_task_assignee ON task (assignee_id);
CREATE INDEX IF NOT EXISTS idx_task_status ON task (status);
CREATE INDEX IF NOT EXISTS idx_weekly_user ON project_weekly_report (user_id);
CREATE INDEX IF NOT EXISTS idx_notification_user ON notification (user_id);
CREATE INDEX IF NOT EXISTS idx_feedback_project ON teacher_feedback (project_id);
CREATE INDEX IF NOT EXISTS idx_feedback_teacher ON teacher_feedback (teacher_id);
CREATE INDEX IF NOT EXISTS idx_achievement_project ON achievement (project_id);
CREATE INDEX IF NOT EXISTS idx_achievement_uploader ON achievement (uploader_id);
CREATE INDEX IF NOT EXISTS idx_achievement_status ON achievement (status);
CREATE INDEX IF NOT EXISTS idx_achievement_competition ON achievement (competition_id);
CREATE INDEX IF NOT EXISTS idx_achievement_milestone ON achievement (milestone_id);
CREATE INDEX IF NOT EXISTS idx_platform_report_dim ON platform_report (dimension, period);
CREATE INDEX IF NOT EXISTS idx_report_status ON content_report (status);
CREATE INDEX IF NOT EXISTS idx_report_reporter ON content_report (reporter_id);
CREATE INDEX IF NOT EXISTS idx_question_tag ON skill_question (tag_id);
CREATE INDEX IF NOT EXISTS idx_assessment_user ON assessment (user_id);
CREATE INDEX IF NOT EXISTS idx_assessment_recruitment ON assessment (recruitment_id);
CREATE INDEX IF NOT EXISTS idx_assessment_status ON assessment (status);
CREATE INDEX IF NOT EXISTS idx_answer_assessment ON assessment_answer (assessment_id);
CREATE INDEX IF NOT EXISTS idx_pref_user ON match_preference (user_id);
CREATE INDEX IF NOT EXISTS idx_pref_recruitment ON match_preference (recruitment_id);
CREATE INDEX IF NOT EXISTS idx_chat_student ON recruitment_chat (student_id);
CREATE INDEX IF NOT EXISTS idx_chat_leader ON recruitment_chat (leader_id);
CREATE INDEX IF NOT EXISTS idx_chat_msg_chat ON recruitment_chat_message (chat_id);
CREATE INDEX IF NOT EXISTS idx_direct_msg_chat ON direct_chat_message (chat_id);
