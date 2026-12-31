package com.competition.team.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 演示岗位一致性:关闭历史重复岗位,并补齐当前用于演示的细分岗位与测评题。
 * 幂等执行,不影响已有业务数据。
 */
@Slf4j
@Component
@Order(5)
@RequiredArgsConstructor
public class DemoPositionConsistencyInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Long team2 = queryLong("SELECT id FROM team WHERE name = '数学建模美赛集训队'");
        Long team6 = queryLong("SELECT id FROM team WHERE name = '校园文创品牌设计小组'");
        Long team1 = queryLong("SELECT id FROM team WHERE name = '智创未来·AI二手交易平台'");
        if (team2 == null || team6 == null) {
            return;
        }

        closeDuplicates(team2, "建模手/写作手");
        closeDuplicates(team6, "视觉设计师");
        closeDuplicates(team6, "文案策划");

        long r18 = ensureRecruitment(team2, "数学建模·建模手",
                "[\"Python\",\"数学建模\",\"数据分析\"]",
                "负责美赛题目的模型构建与编程求解,需要熟悉常见优化与预测模型。",
                1, "AFTER_APPLY", LocalDateTime.of(2027, 1, 31, 23, 59, 59));
        long r19 = ensureRecruitment(team2, "数学建模·论文写作",
                "[\"论文写作\",\"LaTeX\",\"英文\"]",
                "负责建模论文的框架、图表与英文表达,把控整体排版与提交规范。",
                1, "OPTIONAL", LocalDateTime.of(2027, 1, 31, 23, 59, 59));
        long r21 = ensureRecruitment(team6, "文创产品设计师",
                "[\"平面设计\",\"文创\",\"品牌\"]",
                "负责校园文创 IP 与周边产品设计,从文化元素提炼到打样落地。",
                1, "REQUIRED", LocalDateTime.of(2027, 2, 28, 23, 59, 59));
        long r23 = ensureRecruitment(team2, "建模编程手",
                "[]",
                "负责建模赛题的代码实现与数据可视化,零基础也可先投递,负责人审核前完成测评即可。",
                1, "AFTER_APPLY", null);
        long r24 = ensureRecruitment(team2, "建模资料员",
                "[]",
                "负责赛题资料检索与论文排版,测评非必填,有相关经历可提高综合分。",
                1, "OPTIONAL", null);
        long r25 = ensureRecruitment(team2, "建模数据手",
                "[]",
                "负责赛题数据清洗与统计分析,申请前需完成岗位测评,适合有数据分析基础的同学。",
                1, "REQUIRED", null);

        seedQuestions(r18, new String[][]{
                {"美国大学生数学建模竞赛论文的常见结构是?", "摘要-问题重述-模型建立-求解-检验", "只有结论", "日志-代码-截图", "简历-作品集", "A", "1", "完整建模论文需要问题分析、模型、求解与检验。"},
                {"求解线性规划问题常用的工具是?", "Photoshop", "Lingo 或 Python scipy", "Excel 画图", "Git", "B", "1", "Lingo、scipy.optimize 均可求解线性规划。"},
                {"建模前数据预处理的常见步骤是?", "直接删除所有数据", "缺失值处理与归一化", "只保留第一行", "手工改大数值", "B", "1", "缺失值处理与归一化能显著提升模型稳定性。"},
                {"灵敏度分析的目的是?", "美化论文", "检验模型对参数变化的稳定性", "缩短篇幅", "增加图表数量", "B", "1", "灵敏度分析说明结果在参数扰动下是否可靠。"},
                {"美赛 MCM/ICM 论文使用的语言是?", "中文", "英文", "日文", "不作要求", "B", "1", "美赛要求提交英文论文。"}
        });
        seedQuestions(r19, new String[][]{
                {"建模论文中摘要的重要性体现在?", "可以省略", "是评委了解全文的第一窗口", "只写致谢", "只放参考文献", "B", "1", "摘要往往是评委打分的第一依据。"},
                {"论文图表的规范要求是?", "无需编号", "编号、标题与数据来源清晰", "只用截图", "颜色越多越好", "B", "1", "图表须可独立阅读,编号与说明齐全。"},
                {"参考文献引用应遵循?", "随手写书名", "统一规范的引用格式", "不用标注", "只写网址", "B", "1", "统一格式体现学术规范。"},
                {"排版建模论文常用的工具是?", "LaTeX 或 Word", "画图软件", "思维导图", "浏览器", "A", "1", "LaTeX 与 Word 均可,LaTeX 在公式排版上更优。"},
                {"论文结论部分应做到?", "重复摘要原文", "回答题目问题并说明模型局限", "只列代码", "只放图片", "B", "1", "结论需回应问题,并客观说明局限与改进方向。"}
        });
        seedQuestions(r21, new String[][]{
                {"文创产品设计的核心是?", "文化元素与实用载体的结合", "只追求低价", "完全复制现有产品", "只做包装", "A", "1", "文创需要把文化符号转化为可用的产品。"},
                {"校园文创 IP 设计的第一步通常是?", "直接出成品", "调研校园文化符号与受众", "先定价", "先找工厂", "B", "1", "先理解校园文化与目标用户,再进入设计。"},
                {"设计稿落地前的重要环节是?", "直接量产", "小批量打样验证", "取消色彩规范", "忽略材质", "B", "1", "打样能提前发现工艺与成本问题。"},
                {"品牌视觉规范中应统一的是?", "主色与字体", "员工姓名", "物流单号", "服务器配置", "A", "1", "统一的色彩与字体是品牌识别的基础。"},
                {"使用他人插画素材时应注意?", "随意商用", "取得授权或使用原创素材", "改个颜色即可", "无需标注来源", "B", "1", "商用必须确认版权授权,避免侵权。"}
        });
        seedQuestions(r23, new String[][]{
                {"数学建模中,用于衡量模型对训练数据拟合程度的指标是?", "训练误差", "测试误差", "样本数量", "特征维度", "A", "2", "训练误差反映模型对训练数据的拟合程度。"}
        });
        seedQuestions(r24, new String[][]{
                {"撰写数学建模论文时,摘要通常应包含?", "仅研究背景", "模型、方法与主要结论", "只列参考文献", "仅附代码", "B", "2", "摘要需概括问题、模型方法、主要结果与结论。"}
        });
        seedQuestions(r25, new String[][]{
                {"数据预处理中,用于处理缺失值的常见方法是?", "均值填充", "删除数据库", "忽略所有异常", "只保留一列", "A", "2", "均值/中位数/众数填充是常见缺失值处理方式。"}
        });

        if (team1 != null) {
            Long compId = queryLong("SELECT competition_id FROM team WHERE id = ?", team1);
            long rUx = ensureRecruitment(team1, "UI/UX 设计师",
                    "[\"UI设计\",\"文档撰写\"]",
                    "负责交易主流程的交互稿与视觉规范,配合前端完成设计还原。",
                    1, "OPTIONAL", LocalDateTime.now().plusDays(30), compId);
            jdbc.update("UPDATE recruitment SET current_number = 1 WHERE id = ? AND current_number = 0", rUx);
            jdbc.update("DELETE FROM skill_question WHERE recruitment_id = ? AND question = '该岗位最基础的要求是?'", rUx);
            seedQuestions(rUx, new String[][]{
                    {"移动端可点击区域的最小推荐尺寸约为?", "24px", "44px", "64px", "80px", "B", "1", "修改后的解析内容"},
                    {"设计稿交接给前端时,最需要标明的是?", "色号与间距", "后端代码", "数据库表", "服务器配置", "A", "1", "色值、字号与间距是还原设计的关键"},
                    {"界面设计中「对比」的主要作用是?", "建立信息层级", "减少留白", "提高饱和度", "统一字体", "A", "1", "对比用于区分主次与引导注意力"}
            });
            seedTextQuestions(rUx, new String[][]{
                    {"请描述一次你从需求到高保真设计稿的完整流程,并说明你如何验证设计效果。", "2", "关注需求拆解、信息架构、原型迭代与用户验证的完整闭环"},
                    {"如果开发反馈某个交互实现成本过高,你会如何调整方案?", "3", "关注取舍思路、与开发协作方式以及是否保住核心体验"}
            });

            long rBackend = ensureRecruitment(team1, "后端开发工程师",
                    "[\"Java\",\"Spring Boot\",\"MySQL\"]",
                    "负责交易平台后端接口、订单与用户模块开发,需要熟悉 Spring Boot 与 MySQL。",
                    1, "AFTER_APPLY", LocalDateTime.now().plusDays(120), compId);
            seedQuestions(rBackend, new String[][]{
                    {"Spring Boot 中用于声明 REST 控制器的注解是?", "@Controller", "@RestController", "@Service", "@Repository", "B", "2", "@RestController = @Controller + @ResponseBody,直接返回 JSON。"},
                    {"MySQL 中避免全表扫描最有效的手段是?", "增大字段长度", "为查询条件字段建立索引", "开启事务", "使用视图", "B", "1", "合理索引能让查询走 B+ 树定位数据。"},
                    {"JWT 在前后端分离系统里的主要作用是?", "压缩图片", "无状态身份凭证", "数据库备份", "负载均衡", "B", "1", "服务端校验签名即可识别用户,无需保存会话。"},
                    {"HTTP 状态码 404 表示?", "请求成功", "未授权", "资源不存在", "服务器内部错误", "C", "1", "404 Not Found 表示目标资源找不到。"},
                    {"数据库事务 ACID 中的 I 指?", "原子性", "一致性", "隔离性", "持久性", "C", "2", "I = Isolation 隔离性,控制并发事务之间的可见性。"}
            });

            Long s9 = queryLong("SELECT id FROM `user` WHERE username = 'student009'");
            if (s9 != null) {
                ensureApplication(rUx, s9, team1, "设计学院大二,擅长移动端界面与设计规范,可配合前端还原。");
            }
        }

        seedTeam8();
        log.info("演示岗位一致性检查完成");
    }

    /** 关闭历史重复岗位并失效其待处理申请与邀请 */
    private void closeDuplicates(Long teamId, String positionName) {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM recruitment WHERE team_id = ? AND position_name = ?",
                Long.class, teamId, positionName);
        for (Long id : ids) {
            jdbc.update("UPDATE recruitment SET status = 'CLOSED' WHERE id = ?", id);
            jdbc.update("UPDATE application SET status = 'REJECTED', reject_reason = '岗位已关闭(重复岗位合并)', " +
                    "handle_time = CURRENT_TIMESTAMP WHERE recruitment_id = ? AND status IN ('PENDING', 'WAITLIST')", id);
            jdbc.update("UPDATE invitation SET status = 'EXPIRED' WHERE recruitment_id = ? AND status = 'PENDING'", id);
        }
    }

    private long ensureRecruitment(Long teamId, String positionName, String skills, String description,
                                   int neededNumber, String assessmentMode, LocalDateTime deadline) {
        return ensureRecruitment(teamId, positionName, skills, description, neededNumber, assessmentMode, deadline, null);
    }

    private long ensureRecruitment(Long teamId, String positionName, String skills, String description,
                                   int neededNumber, String assessmentMode, LocalDateTime deadline,
                                   Long competitionId) {
        Long existing = queryLong("SELECT id FROM recruitment WHERE team_id = ? AND position_name = ?",
                teamId, positionName);
        if (existing != null) {
            return existing;
        }
        jdbc.update("INSERT INTO recruitment (team_id, competition_id, position_name, skill_requirements, " +
                        "job_description, needed_number, current_number, status, assessment_mode, publish_time, deadline) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 0, 'OPEN', ?, ?, ?)",
                teamId, competitionId, positionName, skills, description, neededNumber, assessmentMode,
                LocalDateTime.now().minusDays(10), deadline);
        Long id = queryLong("SELECT id FROM recruitment WHERE team_id = ? AND position_name = ?",
                teamId, positionName);
        return id == null ? 0L : id;
    }

    private void seedQuestions(long recruitmentId, String[][] rows) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM skill_question WHERE recruitment_id = ?",
                Integer.class, recruitmentId);
        if (count != null && count > 0) {
            return;
        }
        for (String[] row : rows) {
            jdbc.update("INSERT INTO skill_question (tag_id, recruitment_id, question_type, question, " +
                            "option_a, option_b, option_c, option_d, correct_option, difficulty, explanation) " +
                            "VALUES (NULL, ?, 'CHOICE', ?, ?, ?, ?, ?, ?, ?, ?)",
                    recruitmentId, row[0], row[1], row[2], row[3], row[4], row[5],
                    Integer.parseInt(row[6]), row[7]);
        }
    }

    /** 补开放题(仅当该岗位还没有 TEXT 题时) */
    private void seedTextQuestions(long recruitmentId, String[][] rows) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM skill_question WHERE recruitment_id = ? AND question_type = 'TEXT'",
                Integer.class, recruitmentId);
        if (count != null && count > 0) {
            return;
        }
        for (String[] row : rows) {
            jdbc.update("INSERT INTO skill_question (tag_id, recruitment_id, question_type, question, " +
                            "difficulty, explanation) VALUES (NULL, ?, 'TEXT', ?, ?, ?)",
                    recruitmentId, row[0], Integer.parseInt(row[1]), row[2]);
        }
    }

    /** 补一条演示待处理申请(仅当不存在时) */
    private void ensureApplication(long recruitmentId, long userId, long teamId, String selfIntro) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM application WHERE recruitment_id = ? AND user_id = ?",
                Integer.class, recruitmentId, userId);
        if (count != null && count > 0) {
            return;
        }
        jdbc.update("INSERT INTO application (recruitment_id, user_id, team_id, status, self_intro, apply_time) " +
                        "VALUES (?, ?, ?, 'PENDING', ?, CURRENT_TIMESTAMP)",
                recruitmentId, userId, teamId, selfIntro);
    }

    /** 补齐手工演示团队:电商创新·校园助农队 */
    private void seedTeam8() {
        Long competitionId = queryLong(
                "SELECT id FROM competition WHERE name LIKE '%电子商务%' ORDER BY id LIMIT 1");
        Long leaderId = queryLong("SELECT id FROM `user` WHERE username = 'student002'");
        if (competitionId == null || leaderId == null) {
            return;
        }
        Long teamId = queryLong("SELECT id FROM team WHERE name = '电商创新·校园助农队'");
        if (teamId == null) {
            jdbc.update("INSERT INTO team (name, type, leader_id, competition_id, current_size, max_size, " +
                            "status, description) VALUES (?, 'COMPETITION', ?, ?, 1, 4, 'RECRUITING', ?)",
                    "电商创新·校园助农队", leaderId, competitionId,
                    "面向校园助农电商场景，缺运营与前端，欢迎加入。");
            teamId = queryLong("SELECT id FROM team WHERE name = '电商创新·校园助农队'");
        }
        Integer memberCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM team_member WHERE team_id = ? AND user_id = ?",
                Integer.class, teamId, leaderId);
        if (memberCount == null || memberCount == 0) {
            jdbc.update("INSERT INTO team_member (team_id, user_id, role) VALUES (?, ?, 'LEADER')",
                    teamId, leaderId);
            jdbc.update("UPDATE team SET current_size = (SELECT COUNT(*) FROM team_member WHERE team_id = ?) " +
                    "WHERE id = ?", teamId, teamId);
        }

        long rOps = ensureRecruitment(teamId, "电商运营专员",
                "[\"运营策划\",\"数据分析\",\"文案\"]",
                "负责校园助农店铺的日常运营、活动策划与数据复盘,推动销量增长。",
                1, "REQUIRED", LocalDateTime.now().plusDays(90), competitionId);
        seedQuestions(rOps, new String[][]{
                {"电商 GMV 通常指?", "平台注册用户数", "成交总额", "退款金额", "广告曝光数", "B", "1", "GMV = Gross Merchandise Volume,即成交总额。"},
                {"提升商品转化率最直接的运营手段是?", "提高售价", "优化详情页与用户评价", "减少客服", "关闭优惠活动", "B", "1", "详情页与评价直接影响用户下单决策。"},
                {"复购率衡量的是?", "新用户增长", "用户重复购买的比例", "页面点击量", "库存周转", "B", "1", "复购率反映老用户的持续消费意愿。"},
                {"私域流量指的是?", "平台公域推荐位", "可自主反复触达的用户池", "搜索引擎流量", "线下传单", "B", "1", "私域强调可低成本反复触达,如社群、公众号。"},
                {"校园助农项目做直播带货,首要目标是?", "扩大品牌曝光并打开销路", "提高客单价到最高", "减少产品种类", "延长发货周期", "A", "1", "助农场景优先解决销路与品牌认知问题。"}
        });
        long rVideo = ensureRecruitment(teamId, "短视频编导",
                "[\"短视频\",\"剪辑\",\"脚本\"]",
                "负责助农项目的短视频选题、脚本与剪辑,产出有传播力的校园内容。",
                1, "REQUIRED", LocalDateTime.now().plusDays(90), competitionId);
        seedQuestions(rVideo, new String[][]{
                {"短视频的「黄金 3 秒」主要用于?", "片尾挂广告", "抓住观众注意力", "展示团队名单", "字幕校验", "B", "1", "开头 3 秒决定用户是否继续观看。"},
                {"分镜脚本通常包含?", "画面、台词、时长", "只有背景音乐", "只写预算", "只写演员姓名", "A", "1", "分镜脚本用于把画面与节奏提前设计清楚。"},
                {"短视频完播率的含义是?", "点赞人数占比", "看完视频的人数占比", "转发次数", "评论数", "B", "1", "完播率越高,平台越倾向推荐。"},
                {"校园题材短视频选题的关键是?", "贴近学生真实生活", "堆砌网络热词", "越长越好", "避免真人出镜", "A", "1", "真实、有共鸣的校园场景更容易传播。"},
                {"剪辑节奏应如何把握?", "全片同一个速度", "与内容情绪和节奏匹配", "越慢越好", "完全随机", "B", "1", "节奏服务内容,快慢变化才能留住观众。"}
        });
    }

    private Long queryLong(String sql, Object... args) {
        List<Long> values = jdbc.queryForList(sql, Long.class, args);
        return values.isEmpty() ? null : values.get(0);
    }
}
