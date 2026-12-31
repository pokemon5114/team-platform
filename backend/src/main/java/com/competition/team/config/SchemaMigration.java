package com.competition.team.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.List;
import java.util.Locale;

/**
 * 轻量结构迁移:为历史数据库补齐新增字段。
 * schema.sql 中的 CREATE TABLE IF NOT EXISTS 不会给已存在的表加列,
 * 这里通过元数据判断后执行 ALTER,兼容 MySQL 8 与 H2。
 */
@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
public class SchemaMigration implements ApplicationRunner {

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    private record Column(String table, String name, String ddl) {
    }

    private static final List<Column> COLUMNS = List.of(
            new Column("competition", "season", "VARCHAR(30)"),
            new Column("competition", "category", "VARCHAR(50)"),
            new Column("competition", "status", "VARCHAR(20) DEFAULT 'PUBLISHED'"),
            new Column("team", "teacher_id", "BIGINT"),
            new Column("recruitment", "competition_id", "BIGINT"),
            new Column("invitation", "expire_time", "DATETIME"),
            new Column("project", "competition_id", "BIGINT"),
            new Column("task", "outcome", "TEXT"),
            new Column("task", "depend_on_id", "BIGINT"),
            new Column("achievement", "status", "VARCHAR(20) DEFAULT 'PENDING'"),
            new Column("achievement", "review_note", "VARCHAR(500)"),
            new Column("achievement", "reviewer_id", "BIGINT"),
            new Column("achievement", "review_time", "DATETIME"),
            new Column("achievement", "competition_id", "BIGINT"),
            new Column("achievement", "milestone_id", "BIGINT"),
            new Column("achievement", "award_level", "VARCHAR(30)"),
            new Column("achievement", "award_name", "VARCHAR(200)"),
            new Column("achievement", "certificate_no", "VARCHAR(100)"),
            new Column("achievement", "award_date", "DATE"),
            new Column("recruitment", "notify_time", "DATETIME"),
            new Column("recruitment", "assessment_mode", "VARCHAR(20) DEFAULT 'REQUIRED'"),
            new Column("application", "portfolio_url", "VARCHAR(500)"),
            new Column("application", "attachment_name", "VARCHAR(255)"),
            new Column("application", "attachment_path", "VARCHAR(500)"),
            new Column("skill_question", "recruitment_id", "BIGINT"),
            new Column("skill_question", "question_type", "VARCHAR(20) DEFAULT 'CHOICE'"),
            new Column("ai_chat_message", "feedback", "TINYINT DEFAULT 0"),
            new Column("ai_chat_message", "session_id", "BIGINT"),
            new Column("ai_chat_message", "latency_ms", "INT"),
            new Column("ai_chat_message", "token_count", "INT"),
            new Column("ai_chat_message", "status", "VARCHAR(20)"),
            // 技能熟练度:命中标签按熟练度加权(报告 5.6 匹配算法)
            new Column("user_skill_tag", "proficiency", "INT NOT NULL DEFAULT 3")
    );

    @Override
    public void run(ApplicationArguments args) {
        for (Column column : COLUMNS) {
            try {
                if (columnExists(column.table(), column.name())) {
                    continue;
                }
                jdbcTemplate.execute("ALTER TABLE " + column.table() + " ADD COLUMN " + column.name() + " " + column.ddl());
                log.info("数据库结构迁移: {}.{} 已添加", column.table(), column.name());
            } catch (Exception e) {
                log.debug("数据库结构迁移跳过 {}.{}: {}", column.table(), column.name(), e.getMessage());
            }
        }
        // 负责人自定义题目不依赖技能标签,历史库需允许 tag_id 为空
        try {
            jdbcTemplate.execute("ALTER TABLE skill_question MODIFY COLUMN tag_id BIGINT NULL");
        } catch (Exception e) {
            log.debug("skill_question.tag_id 可空迁移跳过: {}", e.getMessage());
        }
        // 文字/开放题没有选项和标准答案,历史库需允许 correct_option 为空;文字答案需要更长的存储
        try {
            jdbcTemplate.execute("ALTER TABLE skill_question MODIFY COLUMN correct_option VARCHAR(2) NULL");
            jdbcTemplate.execute("ALTER TABLE assessment_answer MODIFY COLUMN chosen_option VARCHAR(1000)");
        } catch (Exception e) {
            log.debug("测评答案字段迁移跳过: {}", e.getMessage());
        }
        // 修正历史数据:current_number 语义统一为「待处理(待审核+候补)申请数」
        try {
            jdbcTemplate.update("UPDATE recruitment SET current_number = (" +
                    "SELECT COUNT(*) FROM application a WHERE a.recruitment_id = recruitment.id " +
                    "AND a.status IN ('PENDING', 'WAITLIST'))");
        } catch (Exception e) {
            log.debug("申请数重算跳过: {}", e.getMessage());
        }
    }

    private boolean columnExists(String table, String column) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            for (String tableName : List.of(table, table.toUpperCase(Locale.ROOT), table.toLowerCase(Locale.ROOT))) {
                try (ResultSet rs = meta.getColumns(connection.getCatalog(), null, tableName, null)) {
                    while (rs.next()) {
                        if (column.equalsIgnoreCase(rs.getString("COLUMN_NAME"))) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }
}
