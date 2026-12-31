package com.competition.team.config;

import com.competition.team.common.util.JsonUtils;
import com.competition.team.service.interfaces.StatisticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 演示数据扩充(幂等:已存在 student012 则跳过)。
 *
 * 在 {DataInitializer}、{DemoDataInitializer}、{SmartMatchDataInitializer} 之后执行,
 * 为平台每一张表补充更丰富的样例数据,便于查看页面效果:
 * 用户/档案/标签、竞赛、团队/成员、招募、申请(含候补/已拒绝/已离开)、邀请、
 * 项目/里程碑/任务、通知、教师反馈、成果、报表快照、举报、题库、测评与志愿。
 *
 * 所有写入放在同一事务中,失败整体回滚,不影响系统正常启动。
 */
@Slf4j
@Component
@Order(4)
@RequiredArgsConstructor
public class DemoEnrichmentInitializer implements ApplicationRunner {

    /** 幂等标记:最后一个新增账号 */
    private static final String MARKER_USER = "student012";

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final StatisticsService statisticsService;
    private final PlatformTransactionManager transactionManager;

    @Override
    public void run(ApplicationArguments args) {
        if (queryLong("SELECT id FROM `user` WHERE username = ?", MARKER_USER) != null) {
            return;
        }
        try {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> seed());
            log.info("演示数据扩充完成: 8 个账号、5 个团队、10 个招募岗位、5 个项目、18 份申请、"
                    + "12 项成果、5 条教师反馈、5 条邀请、14 条通知、4 条举报、5 份测评等");
        } catch (Exception e) {
            log.warn("演示数据扩充失败(已回滚,不影响系统正常使用): {}", e.getMessage(), e);
        }
    }

    private void seed() {
        seedUsers();
        seedProfilesAndTags();
        Long blueComp = seedCompetitions();
        Long innovComp = queryLong("SELECT id FROM competition WHERE name LIKE '%创新大赛%' ORDER BY id LIMIT 1");
        Long serviceComp = queryLong("SELECT id FROM competition WHERE name = '中国大学生服务外包创新创业大赛'");
        Long designComp = queryLong("SELECT id FROM competition WHERE name = '中国大学生计算机设计大赛'");

        Long s1 = uid("student001");
        Long s2 = uid("student002");
        Long s3 = uid("student003");
        Long s6 = uid("student006");
        Long s7 = uid("student007");
        Long s8 = uid("student008");
        Long s9 = uid("student009");
        Long s10 = uid("student010");
        Long s11 = uid("student011");
        Long s12 = uid("student012");
        Long t1 = uid("teacher01");
        Long t2 = uid("teacher02");

        // ---------- 团队 + 成员 ----------
        Long team1 = queryLong("SELECT id FROM team WHERE name = '智创未来·AI二手交易平台'");
        Long team2 = queryLong("SELECT id FROM team WHERE name = '数学建模美赛集训队'");

        long team3 = team("蓝桥杯算法冲刺队", "COMPETITION", s6, blueComp, t2, 2, 4, "RECRUITING",
                "备战蓝桥杯省赛,每周三次集中训练,主攻动态规划、图论与搜索。", LocalDateTime.now().minusDays(45));
        member(team3, s6, "LEADER", LocalDateTime.now().minusDays(45));
        member(team3, s10, "MEMBER", LocalDateTime.now().minusDays(35));

        long team4 = team("智慧校园·AI问答助手", "COMPETITION", s7, innovComp, t1, 4, 5, "RECRUITING",
                "面向校园场景的智能问答助手,基于大模型与校园知识库,目标是让新生三分钟找到办事入口。",
                LocalDateTime.now().minusDays(32));
        member(team4, s7, "LEADER", LocalDateTime.now().minusDays(32));
        member(team4, s8, "MEMBER", LocalDateTime.now().minusDays(28));
        member(team4, s9, "MEMBER", LocalDateTime.now().minusDays(26));
        member(team4, s3, "MEMBER", LocalDateTime.now().minusDays(15));

        long team5 = team("服务外包·企业级低代码平台", "COMPETITION", s11, serviceComp, t2, 4, 4, "FULL",
                "面向中小企业的一站式低代码搭建平台,包含表单引擎、流程编排与权限中心。",
                LocalDateTime.now().minusDays(55));
        member(team5, s11, "LEADER", LocalDateTime.now().minusDays(55));
        member(team5, s10, "MEMBER", LocalDateTime.now().minusDays(48));
        member(team5, s12, "MEMBER", LocalDateTime.now().minusDays(48));
        member(team5, s6, "MEMBER", LocalDateTime.now().minusDays(46));

        long team6 = team("校园文创品牌设计小组", "CUSTOM", s9, null, t2, 2, 4, "RECRUITING",
                "为学校文创商店做一套完整的品牌视觉系统,从标志、字体到周边产品落地。",
                LocalDateTime.now().minusDays(20));
        member(team6, s9, "LEADER", LocalDateTime.now().minusDays(20));
        member(team6, s7, "MEMBER", LocalDateTime.now().minusDays(18));

        long team7 = team("计算机设计大赛·数字媒体创作", "COMPETITION", s12, designComp, t1, 3, 3, "CLOSED",
                "以「回声」为题创作一部校园题材数字短片,已完成提交与答辩。", LocalDateTime.now().minusDays(95));
        member(team7, s12, "LEADER", LocalDateTime.now().minusDays(95));
        member(team7, s9, "MEMBER", LocalDateTime.now().minusDays(90));
        member(team7, s11, "MEMBER", LocalDateTime.now().minusDays(88));

        // ---------- 招募岗位 ----------
        long r4 = recruitment(team3, blueComp, "算法竞赛选手", List.of("C++", "算法设计"),
                "参加蓝桥杯省赛个人赛,需要扎实的数据结构与算法基础,能坚持每周集训。",
                1, "OPEN", LocalDateTime.now().minusDays(20), LocalDateTime.now().plusDays(30), null);
        long r5 = recruitment(team3, blueComp, "Java 后端开发", List.of("Java", "Spring Boot", "MySQL"),
                "负责训练营内部题库与刷题统计系统的后端开发,熟悉 Spring Boot 即可。",
                1, "OPEN", LocalDateTime.now().minusDays(6), LocalDateTime.now().plusDays(20), null);
        long r6 = recruitment(team4, innovComp, "前端开发工程师", List.of("Vue.js", "JavaScript"),
                "负责对话界面、消息流渲染与移动端适配,希望有完整的 Vue3 项目经验。",
                1, "OPEN", LocalDateTime.now().minusDays(18), LocalDateTime.now().plusDays(25), null);
        long r7 = recruitment(team4, innovComp, "NLP 算法工程师", List.of("Python", "机器学习"),
                "负责意图识别、检索增强与答案生成链路的调优,有 RAG 经验加分。",
                2, "OPEN", LocalDateTime.now().minusDays(12), LocalDateTime.now().plusDays(40), null);
        long r8 = recruitment(team5, serviceComp, "全栈开发工程师", List.of("Java", "Vue.js", "MySQL"),
                "负责低代码平台的表单引擎与后台管理模块,前后端均可参与。",
                2, "CLOSED", LocalDateTime.now().minusDays(50), LocalDateTime.now().minusDays(5), null);
        long r9 = recruitment(team5, serviceComp, "产品经理", List.of("项目管理", "文档撰写"),
                "负责需求分析、原型设计与商业计划书撰写,需要较强的文档与沟通能力。",
                1, "CLOSED", LocalDateTime.now().minusDays(50), LocalDateTime.now().minusDays(5), null);
        long r10 = recruitment(team6, null, "视觉设计师", List.of("UI设计"),
                "负责品牌标志、字体规范与周边产品视觉呈现,需要提供作品集。",
                2, "OPEN", LocalDateTime.now().minusDays(9), LocalDateTime.now().plusDays(15), null);
        long r11 = recruitment(team7, designComp, "视频剪辑与动效", List.of("UI设计", "文档撰写"),
                "负责短片后期剪辑、字幕与动效包装,有 Premiere / AE 使用经验优先。",
                1, "CLOSED", LocalDateTime.now().minusDays(35), LocalDateTime.now().minusDays(10), null);
        long r12 = recruitment(team1, innovComp, "UI/UX 设计师", List.of("UI设计", "文档撰写"),
                "负责交易主流程的交互稿与视觉规范,配合前端完成设计还原。",
                1, "OPEN", LocalDateTime.now().minusDays(4), LocalDateTime.now().plusDays(30), null);
        long r13 = recruitment(team6, null, "文案策划", List.of("文档撰写"),
                "负责品牌故事、产品文案与新媒体内容策划,每周投入 6 小时左右。",
                1, "OPEN", LocalDateTime.now().minusDays(8), LocalDateTime.now().plusDays(18), null);

        // ---------- 项目 / 里程碑 / 任务 ----------
        long p4 = project("蓝桥杯算法冲刺训练计划", "CUSTOM", null, team3, s6, "IN_PROGRESS",
                "以省赛一等奖为目标,按专题刷题 + 真题模拟 + 赛前冲刺三阶段推进。",
                LocalDateTime.now().minusDays(40).toLocalDate(), LocalDateTime.now().plusDays(50).toLocalDate(),
                LocalDateTime.now().minusDays(40));
        jdbc.update("UPDATE team SET project_id = ? WHERE id = ?", p4, team3);
        long p4m1 = milestone(p4, "基础算法强化", "动态规划、图论、搜索三大专题", LocalDateTime.now().minusDays(25), "COMPLETED", 1);
        long p4m2 = milestone(p4, "真题模拟", "近五年省赛真题限时模拟与复盘", LocalDateTime.now().plusDays(10), "IN_PROGRESS", 2);
        long p4m3 = milestone(p4, "赛前冲刺", "模板整理、策略确定与状态调整", LocalDateTime.now().plusDays(45), "PENDING", 3);
        task(p4, p4m1, s6, "动态规划专题训练", "背包、区间 DP、树形 DP 共 30 题", "完成 30 题并整理 8 个模板",
                "DONE", 1, LocalDateTime.now().minusDays(28), LocalDateTime.now().minusDays(35), LocalDateTime.now().minusDays(26));
        task(p4, p4m1, s10, "图论最短路专题训练", "Dijkstra、SPFA、Floyd 及分层图", "完成 24 题,错误率降到 15%",
                "DONE", 2, LocalDateTime.now().minusDays(26), LocalDateTime.now().minusDays(33), LocalDateTime.now().minusDays(27));
        task(p4, p4m2, s6, "近五年省赛真题模拟(一)", "按正式赛制 4 小时模拟", "省赛 2021 真题 78 分",
                "DONE", 1, LocalDateTime.now().minusDays(12), LocalDateTime.now().minusDays(15), LocalDateTime.now().minusDays(12));
        task(p4, p4m2, s10, "近五年省赛真题模拟(二)", "重点复盘动态规划与图论失分点", null,
                "IN_PROGRESS", 1, LocalDateTime.now().plusDays(5), LocalDateTime.now().minusDays(4), null);
        task(p4, p4m2, s6, "整理算法模板与错题本", "按专题沉淀可复用代码模板", null,
                "IN_PROGRESS", 2, LocalDateTime.now().plusDays(8), LocalDateTime.now().minusDays(3), null);
        task(p4, p4m3, s6, "赛前策略与分工会议", "确定比赛策略、时间分配与应急预案", null,
                "TODO", 3, LocalDateTime.now().plusDays(42), null, null);

        long p5 = project("校园AI问答助手", "COMPETITION", innovComp, team4, s7, "IN_PROGRESS",
                "基于大模型与校园知识库的问答助手,覆盖选课、报销、场馆预约等高频场景。",
                LocalDateTime.now().minusDays(30).toLocalDate(), LocalDateTime.now().plusDays(60).toLocalDate(),
                LocalDateTime.now().minusDays(30));
        jdbc.update("UPDATE team SET project_id = ? WHERE id = ?", p5, team4);
        long p5m1 = milestone(p5, "需求与语料准备", "梳理高频问题并构建校园知识库", LocalDateTime.now().minusDays(18), "COMPLETED", 1);
        long p5m2 = milestone(p5, "模型接入与联调", "完成检索增强链路与前后端联调", LocalDateTime.now().plusDays(15), "IN_PROGRESS", 2);
        long p5m3 = milestone(p5, "灰度测试与答辩", "面向新生灰度试用并准备答辩", LocalDateTime.now().plusDays(55), "PENDING", 3);
        task(p5, p5m1, s8, "收集校园 FAQ 与办事流程语料", "覆盖 12 个部门、约 2.3 万条问答", "语料已清洗入库",
                "DONE", 1, LocalDateTime.now().minusDays(20), LocalDateTime.now().minusDays(28), LocalDateTime.now().minusDays(19));
        task(p5, p5m1, s7, "对话界面与消息流设计", "完成主对话页与引用来源展示", "设计稿已评审通过",
                "DONE", 2, LocalDateTime.now().minusDays(22), LocalDateTime.now().minusDays(27), LocalDateTime.now().minusDays(20));
        task(p5, p5m2, s8, "RAG 检索链路搭建", "向量化、召回与重排三段式优化", null,
                "IN_PROGRESS", 1, LocalDateTime.now().plusDays(10), LocalDateTime.now().minusDays(10), null);
        task(p5, p5m2, s3, "意图识别与兜底策略", "低置信度问题引导转人工", null,
                "IN_PROGRESS", 2, LocalDateTime.now().plusDays(12), LocalDateTime.now().minusDays(8), null);
        task(p5, p5m3, s9, "灰度测试与反馈收集", "选取 200 名新生试用并回收问卷", null,
                "TODO", 2, LocalDateTime.now().plusDays(45), null, null);
        task(p5, p5m3, s7, "答辩 PPT 与演示脚本", "突出校园场景与技术创新点", null,
                "TODO", 1, LocalDateTime.now().plusDays(50), null, null);

        long p6 = project("企业级低代码平台", "COMPETITION", serviceComp, team5, s11, "IN_PROGRESS",
                "面向中小企业的低代码平台,提供表单引擎、流程编排、权限中心与一键部署能力。",
                LocalDateTime.now().minusDays(55).toLocalDate(), LocalDateTime.now().plusDays(35).toLocalDate(),
                LocalDateTime.now().minusDays(55));
        jdbc.update("UPDATE team SET project_id = ? WHERE id = ?", p6, team5);
        long p6m1 = milestone(p6, "平台架构设计", "完成领域模型、技术选型与接口规范", LocalDateTime.now().minusDays(30), "COMPLETED", 1);
        long p6m2 = milestone(p6, "表单引擎开发", "表单渲染、校验与数据联动", LocalDateTime.now().plusDays(15), "IN_PROGRESS", 2);
        long p6m3 = milestone(p6, "交付与路演", "部署演示环境并准备商业计划书", LocalDateTime.now().plusDays(30), "PENDING", 3);
        task(p6, p6m1, s11, "领域模型与架构设计", "确定模块边界与核心数据模型", "架构说明书 v1.1 已归档",
                "DONE", 1, LocalDateTime.now().minusDays(35), LocalDateTime.now().minusDays(50), LocalDateTime.now().minusDays(32));
        task(p6, p6m1, s12, "接口规范与权限模型", "统一 REST 规范,设计 RBAC 模型", "接口文档已同步",
                "DONE", 2, LocalDateTime.now().minusDays(33), LocalDateTime.now().minusDays(45), LocalDateTime.now().minusDays(31));
        task(p6, p6m2, s12, "表单渲染引擎核心实现", "支持拖拽配置与 JSON 驱动渲染", null,
                "IN_PROGRESS", 1, LocalDateTime.now().plusDays(10), LocalDateTime.now().minusDays(20), null);
        task(p6, p6m2, s10, "流程编排与权限模块", "流程节点配置与运行时鉴权", null,
                "IN_PROGRESS", 1, LocalDateTime.now().plusDays(12), LocalDateTime.now().minusDays(16), null);
        task(p6, p6m3, s6, "部署脚本与演示环境", "Docker Compose 一键启动", null,
                "TODO", 2, LocalDateTime.now().plusDays(26), null, null);

        long p7 = project("校园文创品牌 VIS 设计", "CUSTOM", null, team6, s9, "PLANNING",
                "为校园文创商店构建完整品牌视觉系统,包含标志、色彩、字体与周边应用。",
                LocalDateTime.now().minusDays(15).toLocalDate(), LocalDateTime.now().plusDays(75).toLocalDate(),
                LocalDateTime.now().minusDays(15));
        jdbc.update("UPDATE team SET project_id = ? WHERE id = ?", p7, team6);
        long p7m1 = milestone(p7, "品牌调研", "用户访谈与竞品视觉分析", LocalDateTime.now().plusDays(10), "IN_PROGRESS", 1);
        long p7m2 = milestone(p7, "视觉方案", "标志与主视觉方案三选一", LocalDateTime.now().plusDays(50), "PENDING", 2);
        task(p7, p7m1, s9, "校内文创需求访谈", "访谈文创商店负责人与 10 名学生", "已输出 6 条核心洞察",
                "DONE", 1, LocalDateTime.now().minusDays(6), LocalDateTime.now().minusDays(12), LocalDateTime.now().minusDays(7));
        task(p7, p7m1, s7, "竞品品牌视觉分析", "对比 5 所高校文创品牌", null,
                "IN_PROGRESS", 2, LocalDateTime.now().plusDays(8), LocalDateTime.now().minusDays(5), null);
        task(p7, p7m2, s9, "主视觉草图三套", "围绕「青春 · 校园 · 记忆」三个方向", null,
                "TODO", 1, LocalDateTime.now().plusDays(40), null, null);

        long p8 = project("数字媒体作品《回声》", "COMPETITION", designComp, team7, s12, "COMPLETED",
                "以校园回声为线索的 8 分钟数字短片,获省计算机设计大赛数字媒体类三等奖。",
                LocalDateTime.now().minusDays(90).toLocalDate(), LocalDateTime.now().minusDays(10).toLocalDate(),
                LocalDateTime.now().minusDays(90));
        jdbc.update("UPDATE team SET project_id = ? WHERE id = ?", p8, team7);
        long p8m1 = milestone(p8, "剧本与分镜", "完成剧本终稿与分镜脚本", LocalDateTime.now().minusDays(70), "COMPLETED", 1);
        long p8m2 = milestone(p8, "拍摄与剪辑", "完成实景拍摄、剪辑与配乐", LocalDateTime.now().minusDays(30), "COMPLETED", 2);
        long p8m3 = milestone(p8, "提交与答辩", "作品提交与线上答辩", LocalDateTime.now().minusDays(12), "COMPLETED", 3);
        task(p8, p8m1, s12, "剧本创作与分镜绘制", "三幕结构,共计 42 个镜头", "剧本终稿与分镜表已归档",
                "DONE", 1, LocalDateTime.now().minusDays(72), LocalDateTime.now().minusDays(88), LocalDateTime.now().minusDays(70));
        task(p8, p8m2, s11, "校园实景拍摄", "拍摄 3 天,覆盖教学楼、操场与宿舍", "素材共 180GB",
                "DONE", 1, LocalDateTime.now().minusDays(45), LocalDateTime.now().minusDays(60), LocalDateTime.now().minusDays(43));
        task(p8, p8m2, s9, "剪辑与配乐", "粗剪、精剪与原创配乐", "成片 8 分 12 秒",
                "DONE", 1, LocalDateTime.now().minusDays(32), LocalDateTime.now().minusDays(40), LocalDateTime.now().minusDays(31));
        task(p8, p8m3, s12, "作品提交与线上答辩", "提交作品并完成 10 分钟答辩", "获省三等奖",
                "DONE", 1, LocalDateTime.now().minusDays(14), LocalDateTime.now().minusDays(20), LocalDateTime.now().minusDays(13));

        // ---------- 申请(含待审核 / 候补 / 通过 / 拒绝 / 已离开) ----------
        application(r4, s12, team3, "计算机学院大四,蓝桥杯省一,熟悉数据结构与算法设计,希望一起冲国赛。",
                "https://github.com/demo/acm-notes", "PENDING", null, LocalDateTime.now().minusDays(15));
        application(r4, s11, team3, "经管学院大二,自学算法一年,想通过竞赛补齐技术短板。",
                null, "PENDING", null, LocalDateTime.now().minusDays(14));
        application(r6, s3, team4, "软件学院大二,用 Vue3 做过三个项目,可负责对话界面与组件化开发。",
                "https://gitee.com/demo/chat-ui", "APPROVED", null, LocalDateTime.now().minusDays(16));
        application(r6, s2, team4, "熟悉 Vue3 与交互细节,做过校园类产品,希望参与 AI 产品的界面打磨。",
                "https://gitee.com/demo/campus-errand", "WAITLIST", null, LocalDateTime.now().minusDays(10));
        application(r7, s10, team4, "电子信息学院大三,做过文本分类课程项目,希望深入 RAG 方向。",
                "https://github.com/demo/text-classification", "PENDING", null, LocalDateTime.now().minusDays(11));
        application(r7, s12, team4, "对检索增强生成有实践,可承担数据清洗与效果评估。",
                null, "PENDING", null, LocalDateTime.now().minusDays(9));
        application(r8, s10, team5, "熟悉 Java 与前端基础,希望参与低代码平台的后端模块。",
                null, "APPROVED", null, LocalDateTime.now().minusDays(46));
        application(r8, s6, team5, "有 Spring Boot 项目经验,可负责表单引擎服务端。",
                "https://github.com/demo/form-engine", "APPROVED", null, LocalDateTime.now().minusDays(46));
        application(r8, s8, team5, "数据方向背景,希望参与平台的权限与数据分析模块。",
                null, "LEFT", null, LocalDateTime.now().minusDays(44));
        application(r9, s9, team5, "设计学院大二,做过完整产品原型与商业计划书。",
                null, "REJECTED", "更希望候选人有 B 端产品经验,欢迎关注后续岗位", LocalDateTime.now().minusDays(47));
        application(r9, s7, team5, "前端背景,希望转产品方向,文档能力较强。",
                null, "REJECTED", "岗位已由团队内部成员转岗,感谢关注", LocalDateTime.now().minusDays(46));
        application(r10, s7, team6, "有品牌视觉与周边设计经验,可提供完整作品集。",
                "https://demo.design/portfolio/wudi", "APPROVED", null, LocalDateTime.now().minusDays(8));
        application(r10, s11, team6, "经管背景,希望参与文创产品的商业与视觉结合。",
                null, "PENDING", null, LocalDateTime.now().minusDays(6));
        application(r10, s6, team6, "平时喜欢摄影,但对视觉设计经验较少。",
                null, "REJECTED", "需要提供视觉设计作品集,本轮暂不通过", LocalDateTime.now().minusDays(5));
        application(r11, s9, team7, "负责短片的视觉风格与动效包装,已参与前期分镜。",
                null, "APPROVED", null, LocalDateTime.now().minusDays(32));
        application(r12, s9, team1, "设计学院大二,擅长移动端界面与设计规范,可配合前端还原。",
                "https://demo.design/portfolio/fengxue", "PENDING", null, LocalDateTime.now().minusDays(2));

        Long r3 = queryLong("SELECT id FROM recruitment WHERE position_name = '建模手/写作手' AND team_id = ?", team2);
        if (r3 != null) {
            application(r3, s8, team2, "数学学院大四,参加过两次数模竞赛,负责建模与论文写作。",
                    "https://github.com/demo/mcm-paper", "PENDING", null, LocalDateTime.now().minusDays(3));
            application(r3, s10, team2, "有 Python 编程基础,希望系统学习数学建模。",
                    null, "PENDING", null, LocalDateTime.now().minusDays(2));
        }

        // ---------- 邀请 ----------
        invitation(team6, s3, r10, "看到你的 UI 与文档能力,文创品牌项目很需要你,一起做一套完整 VIS!",
                "PENDING", LocalDateTime.now().plusDays(7), LocalDateTime.now().minusDays(4), null);
        invitation(team3, s12, r4, "你的算法基础很扎实,邀请你加入算法冲刺队一起备赛。",
                "REJECTED", LocalDateTime.now().plusDays(7), LocalDateTime.now().minusDays(13), LocalDateTime.now().minusDays(12));
        invitation(team5, s8, r8, "低代码平台还缺一位数据方向的同学,邀请你加入。",
                "EXPIRED", LocalDateTime.now().minusDays(10), LocalDateTime.now().minusDays(24), null);
        invitation(team1, s12, r12, "AI 二手交易平台正在找 UI/UX 设计,邀请你加入负责设计规范。",
                "PENDING", LocalDateTime.now().plusDays(7), LocalDateTime.now().minusDays(3), null);
        invitation(team3, s11, r4, "你的学习热情很打动人,邀请你加入训练营一起训练。",
                "ACCEPTED", LocalDateTime.now().plusDays(7), LocalDateTime.now().minusDays(10), LocalDateTime.now().minusDays(9));
        member(team3, s11, "MEMBER", LocalDateTime.now().minusDays(9));
        // 团队邀请教师担任指导教师(教师端「我的邀请」)
        invitation(team2, t1, null, "数学建模美赛集训队希望邀请你担任指导教师,指导备赛计划与论文写作。",
                "PENDING", LocalDateTime.now().plusDays(7), LocalDateTime.now().minusDays(1), null);

        // ---------- 教师反馈 ----------
        feedback(p4, t2, 4, "训练计划安排合理,两名队员的刷题量都很扎实。真题模拟阶段要重点复盘失分点,不要只追求题量。",
                "建议每周固定一次错题复盘会,并记录每类题型的平均耗时。", LocalDateTime.now().minusDays(12));
        feedback(p5, t1, 5, "校园场景选得准,语料建设比模型选型更重要。当前检索链路的方向正确,建议补充引用来源以提升可信度。",
                "灰度测试阶段重点收集「答非所问」的案例,作为下一轮优化的依据。", LocalDateTime.now().minusDays(9));
        feedback(p6, t2, 3, "平台功能覆盖面不错,但表单引擎的边界还需要收敛,避免在有限周期内做得过宽。",
                "建议优先打磨表单渲染与权限两个核心能力,流程编排可作为演示亮点但不必做全。", LocalDateTime.now().minusDays(7));
        feedback(p8, t1, 5, "作品完成度高,叙事完整,镜头语言有想法。答辩时对技术实现部分的阐述还可以更充分。",
                "建议把拍摄与剪辑的技术流程整理成一页答辩材料。", LocalDateTime.now().minusDays(16));

        // ---------- 成果 ----------
        achievement(p4, team3, s6, "省赛真题题解合集", "CODE",
                "近五年蓝桥杯省赛真题的完整题解与复杂度分析。", "APPROVED",
                "题解完整,建议补充易错点总结。", t2, LocalDateTime.now().minusDays(18), LocalDateTime.now().minusDays(22));
        achievement(p4, team3, s10, "算法模板库", "DOCUMENT",
                "覆盖动态规划、图论、字符串与数论的 28 个可复用模板。", "APPROVED",
                "模板质量较高,已归档。", t2, LocalDateTime.now().minusDays(15), LocalDateTime.now().minusDays(20));
        achievement(p4, team3, s6, "训练周报 Week6", "DOCUMENT",
                "本周刷题 42 道,模拟赛 78 分,失分集中在图论建模。", "PENDING",
                null, null, null, LocalDateTime.now().minusDays(3));
        achievement(p5, team4, s8, "校园 FAQ 语料集(2.3 万条)", "DATA",
                "覆盖 12 个部门的高频问答语料,已完成清洗与去重。", "APPROVED",
                "数据质量良好,注意脱敏。", t1, LocalDateTime.now().minusDays(14), LocalDateTime.now().minusDays(19));
        achievement(p5, team4, s9, "AI 问答助手需求规格说明书 v1.0", "DOCUMENT",
                "包含用户画像、核心场景与交互流程。", "APPROVED",
                "结构清晰,同意归档。", t1, LocalDateTime.now().minusDays(16), LocalDateTime.now().minusDays(21));
        achievement(p5, team4, s7, "AI 问答助手原型演示视频", "OTHER",
                "3 分钟演示从提问到引用来源展示的完整流程。", "PENDING",
                null, null, null, LocalDateTime.now().minusDays(4));
        achievement(p6, team5, s11, "低代码平台架构设计说明书", "DOCUMENT",
                "模块划分、技术选型与关键接口设计。", "APPROVED",
                "架构清晰,后续注意性能指标。", t2, LocalDateTime.now().minusDays(30), LocalDateTime.now().minusDays(34));
        achievement(p6, team5, s12, "表单引擎核心代码", "CODE",
                "JSON 驱动渲染与动态校验的核心实现。", "PENDING",
                null, null, null, LocalDateTime.now().minusDays(2));
        achievement(p7, team6, s9, "校园文创品牌 VIS 手册", "DOCUMENT",
                "标志、色彩、字体与周边应用的完整规范。", "PENDING",
                null, null, null, LocalDateTime.now().minusDays(5));
        achievement(p7, team6, s9, "主视觉海报三套", "OTHER",
                "围绕「青春 · 校园 · 记忆」的三套主视觉方案。", "APPROVED",
                "方案二更贴合校园气质。", t2, LocalDateTime.now().minusDays(4), LocalDateTime.now().minusDays(6));
        achievement(p8, team7, s12, "数字媒体作品《回声》成片", "OTHER",
                "8 分 12 秒校园题材数字短片。", "APPROVED",
                "作品完成度高,同意归档。", t1, LocalDateTime.now().minusDays(18), LocalDateTime.now().minusDays(25));
        achievement(p8, team7, s12, "获奖证明:省计算机设计大赛三等奖", "AWARD",
                "2026 年中国大学生计算机设计大赛省赛三等奖证书。", "APPROVED",
                "证书已核验。", t1, LocalDateTime.now().minusDays(10), LocalDateTime.now().minusDays(11));

        // ---------- 通知 ----------
        notification(s2, "APPLICATION", "已进入候补队列",
                "你申请的「智慧校园·AI问答助手」- 前端开发工程师 名额已满,已进入候补队列,名额空出后将自动递补。",
                0, LocalDateTime.now().minusHours(6));
        notification(s2, "SYSTEM", "欢迎使用高校双向组队平台", "完善能力档案并添加技能标签,可以获得更精准的岗位推荐。",
                1, LocalDateTime.now().minusDays(30));
        notification(s7, "TEAM", "团队创建成功", "你的团队「智慧校园·AI问答助手」已创建,快去发布招募岗位吧。",
                1, LocalDateTime.now().minusDays(32));
        notification(s7, "APPLICATION", "收到新的入队申请", "郑楠、冯雪、王五 申请加入「智慧校园·AI问答助手」。",
                0, LocalDateTime.now().minusDays(15));
        notification(s7, "PROJECT", "任务即将到期", "任务「RAG 检索链路搭建」将在 10 天后到期,请及时更新进度。",
                0, LocalDateTime.now().minusDays(1));
        notification(s9, "INVITATION", "收到入队邀请", "王五 邀请你加入「校园文创品牌设计小组」- 视觉设计师。",
                0, LocalDateTime.now().minusDays(4));
        notification(s9, "FEEDBACK", "收到教师反馈", "李老师 对项目「校园文创品牌 VIS 设计」给出了新的反馈与建议。",
                0, LocalDateTime.now().minusDays(6));
        notification(s6, "RECRUITMENT", "招募岗位无人申请", "岗位「Java 后端开发」已发布 6 天仍无申请,建议调整技能要求或扩大宣传。",
                0, LocalDateTime.now().minusDays(1));
        notification(s11, "ACHIEVEMENT", "成果审核通过", "成果「低代码平台架构设计说明书」已通过教师审核。",
                1, LocalDateTime.now().minusDays(30));
        notification(s12, "APPLICATION", "入队申请被拒绝", "很遗憾,你在「蓝桥杯算法冲刺队」- 算法竞赛选手 的邀请未通过。",
                0, LocalDateTime.now().minusDays(12));
        notification(s8, "APPLICATION", "申请状态更新", "你在「服务外包·企业级低代码平台」的申请状态已更新。",
                1, LocalDateTime.now().minusDays(30));
        notification(t1, "ACHIEVEMENT", "有新的成果待审核", "「AI 问答助手原型演示视频」「表单引擎核心代码」等 4 项成果等待审核。",
                0, LocalDateTime.now().minusDays(2));
        notification(t2, "TEAM", "新团队已绑定", "「蓝桥杯算法冲刺队」「服务外包·企业级低代码平台」已绑定你为指导教师。",
                1, LocalDateTime.now().minusDays(45));
        notification(uid("admin"), "AUDIT", "有新的举报待处理", "当前有 2 条内容举报处于待处理状态,请及时审核。",
                0, LocalDateTime.now().minusHours(10));

        // ---------- 举报 ----------
        Long video = queryLong("SELECT id FROM achievement WHERE name = 'AI 问答助手原型演示视频'");
        Long team6Id = team6;
        Long r5Id = r5;
        contentReport("ACHIEVEMENT", video, "AI 问答助手原型演示视频", "涉嫌侵权",
                "演示视频中的背景音乐疑似未获得授权,建议核实。", s2, "PENDING", null, null, null,
                LocalDateTime.now().minusDays(2));
        contentReport("TEAM", team6Id, "校园文创品牌设计小组", "信息不实",
                "团队简介中写的合作方尚未确认,希望平台核实。", s11, "REJECTED", "经核实团队已提供合作意向证明,举报不成立。",
                uid("admin"), LocalDateTime.now().minusDays(3), LocalDateTime.now().minusDays(4));
        contentReport("RECRUITMENT", r5Id, "Java 后端开发", "虚假宣传",
                "岗位描述与实际工作内容不符,长期不处理申请。", s10, "RESOLVED", "已提醒负责人补充岗位说明并尽快处理申请。",
                uid("admin"), LocalDateTime.now().minusDays(5), LocalDateTime.now().minusDays(6));
        contentReport("PROJECT", p7, "校园文创品牌 VIS 设计", "其他",
                "项目描述中使用了未经授权的校徽素材。", s9, "PENDING", null, null, null,
                LocalDateTime.now().minusHours(20));

        // ---------- 题库 ----------
        seedQuestions();

        // ---------- 测评记录与作答明细 ----------
        assessment(s12, r4, "算法设计", "C++", 4, LocalDateTime.now().minusDays(12));
        assessment(s3, r6, "Vue.js", "JavaScript", 5, LocalDateTime.now().minusDays(14));
        assessment(s2, r6, "Vue.js", "JavaScript", 5, LocalDateTime.now().minusDays(9));
        assessment(s10, r7, "Python", "机器学习", 3, LocalDateTime.now().minusDays(8));
        assessment(s9, r12, "UI设计", "文档撰写", 4, LocalDateTime.now().minusDays(1));

        // ---------- 双向志愿 ----------
        preference(s8, r4, 1);
        preference(s8, r7, 2);
        preference(s10, r7, 1);
        preference(s10, r12, 2);
        preference(s11, r4, 1);
        preference(s12, r4, 1);
        preference(s3, r12, 1);
        preference(s9, r10, 1);
        preference(s9, r12, 2);
        preference(s2, r6, 1);

        // ---------- 统计口径修正 ----------
        jdbc.update("UPDATE recruitment SET current_number = (SELECT COUNT(*) FROM application a "
                + "WHERE a.recruitment_id = recruitment.id AND a.status IN ('PENDING', 'WAITLIST'))");
        jdbc.update("UPDATE team SET current_size = (SELECT COUNT(*) FROM team_member m WHERE m.team_id = team.id)");

        // ---------- 报表快照(基于扩充后的真实统计数据生成) ----------
        Long admin = uid("admin");
        statisticsService.snapshot(admin, "OVERVIEW", "ALL");
        statisticsService.snapshot(admin, "COLLEGE", "MONTH");
        statisticsService.snapshot(admin, "TAG", "WEEK");
    }

    // ================= 数据写入辅助方法 =================

    private void seedUsers() {
        String pwd = passwordEncoder.encode("student123");
        String teacherPwd = passwordEncoder.encode("teacher123");
        LocalDateTime now = LocalDateTime.now();
        createUser("student006", pwd, "周雨", "2024001006", "计算机学院", 3, "STUDENT", "student006@example.com", "13800000006", now.minusDays(60));
        createUser("student007", pwd, "吴迪", "2024001007", "软件学院", 2, "STUDENT", "student007@example.com", "13800000007", now.minusDays(58));
        createUser("student008", pwd, "郑楠", "2024001008", "数学学院", 4, "STUDENT", "student008@example.com", "13800000008", now.minusDays(56));
        createUser("student009", pwd, "冯雪", "2024001009", "设计学院", 2, "STUDENT", "student009@example.com", "13800000009", now.minusDays(54));
        createUser("student010", pwd, "陈昊", "2024001010", "电子信息学院", 3, "STUDENT", "student010@example.com", "13800000010", now.minusDays(52));
        createUser("student011", pwd, "林小满", "2024001011", "经济管理学院", 2, "STUDENT", "student011@example.com", "13800000011", now.minusDays(50));
        createUser("student012", pwd, "何俊", "2024001012", "计算机学院", 4, "STUDENT", "student012@example.com", "13800000012", now.minusDays(48));
        createUser("teacher02", teacherPwd, "李老师", "T2002", "软件学院", null, "TEACHER", "teacher02@example.com", "13900000002", now.minusDays(90));
    }

    private void createUser(String username, String password, String realName, String studentNo, String college,
                            Integer grade, String role, String email, String phone, LocalDateTime createTime) {
        if (queryLong("SELECT id FROM `user` WHERE username = ?", username) != null) {
            return;
        }
        insert("INSERT INTO `user` (username, password, real_name, student_no, college, grade, role, email, phone, "
                        + "create_time, update_time) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                username, password, realName, studentNo, college, grade, role, email, phone, createTime, createTime);
    }

    private void seedProfilesAndTags() {
        profile("student006", "计算机学院大三,专注 Java 后端与算法竞赛,蓝桥杯省一。",
                "校园二手平台后端开发;ACM 校队集训一年,累计刷题 600+。",
                "蓝桥杯省赛一等奖;校 ACM 程序设计竞赛银奖", 20);
        tags("student006", "Java", "Spring Boot", "MySQL", "算法设计", "Git");

        profile("student007", "软件学院大二,前端与交互设计爱好者,关注 AI 产品体验。",
                "两个 Vue3 课程项目前端负责人;独立完成校园跑腿小程序界面。",
                "校网页设计大赛二等奖", 16);
        tags("student007", "Vue.js", "JavaScript", "UI设计", "Git");

        profile("student008", "数学学院大四,机器学习与数据建模方向,准备读研。",
                "美赛参与经历;Kaggle 课程竞赛进入前 10%;负责过文本分类课程项目。",
                "全国大学生数学建模竞赛省一等奖", 22);
        tags("student008", "Python", "机器学习", "数据分析", "数学建模");

        profile("student009", "设计学院大二,视觉与品牌设计方向,擅长把想法落成方案。",
                "校园文创大赛主视觉设计;为 3 个学生项目提供 UI 支持。",
                "省大学生艺术展演三等奖", 14);
        tags("student009", "UI设计", "文档撰写", "项目管理");

        profile("student010", "电子信息学院大三,C++ 与嵌入式算法,喜欢用竞赛检验学习成果。",
                "智能小车竞赛主力;算法课程助教,负责习题课讲解。",
                "全国大学生电子设计竞赛省二等奖", 18);
        tags("student010", "C++", "算法设计", "Python", "数据分析");

        profile("student011", "经管学院大二,产品与项目管理方向,擅长把技术方案讲清楚。",
                "互联网+校赛商业计划书主笔;学院科创社团活动统筹。",
                "校创新创业大赛三等奖", 15);
        tags("student011", "数据分析", "文档撰写", "项目管理", "Git");

        profile("student012", "计算机学院大四,全栈与算法,正在准备保研。",
                "两段企业级项目实习;维护一个 200+ star 的开源表单引擎项目。",
                "中国大学生计算机设计大赛省一等奖", 24);
        tags("student012", "Java", "Vue.js", "MySQL", "Spring Boot", "算法设计");

        // 修正早期演示数据中遗漏的标签,保证能力门槛校验可通过
        ensureTag("student002", "文档撰写");
        ensureTag("student003", "UI设计");
        ensureTag("student005", "算法设计");
    }

    private Long seedCompetitions() {
        LocalDateTime now = LocalDateTime.now();
        competition("中国大学生服务外包创新创业大赛", "创新创业",
                now.minusDays(25), now.plusDays(95), 5,
                "面向服务外包领域的创新创业赛事,鼓励以软件服务解决真实行业问题。");
        competition("中国大学生计算机设计大赛", "设计开发",
                now.minusDays(15), now.plusDays(75), 4,
                "覆盖软件应用、数字媒体、人工智能等赛道的综合性设计竞赛。");
        return queryLong("SELECT id FROM competition WHERE name LIKE '%蓝桥杯%' ORDER BY id LIMIT 1");
    }

    private void competition(String name, String category, LocalDateTime signUpStart, LocalDateTime signUpEnd,
                             int maxTeamSize, String description) {
        if (queryLong("SELECT id FROM competition WHERE name = ?", name) != null) {
            return;
        }
        insert("INSERT INTO competition (name, season, description, category, sign_up_start, sign_up_end, "
                        + "max_team_size, status, create_time) VALUES (?,?,?,?,?,?,?,?,?)",
                name, String.valueOf(LocalDateTime.now().getYear()), description, category,
                signUpStart, signUpEnd, maxTeamSize, "PUBLISHED", LocalDateTime.now().minusDays(30));
    }

    private long team(String name, String type, Long leaderId, Long competitionId, Long teacherId,
                      int currentSize, int maxSize, String status, String description, LocalDateTime createTime) {
        Long exists = queryLong("SELECT id FROM team WHERE name = ?", name);
        if (exists != null) {
            return exists;
        }
        return insert("INSERT INTO team (name, type, leader_id, competition_id, teacher_id, current_size, max_size, "
                        + "status, description, create_time) VALUES (?,?,?,?,?,?,?,?,?,?)",
                name, type, leaderId, competitionId, teacherId, currentSize, maxSize, status, description, createTime);
    }

    private void member(long teamId, long userId, String role, LocalDateTime joinTime) {
        if (queryLong("SELECT id FROM team_member WHERE team_id = ? AND user_id = ?", teamId, userId) != null) {
            return;
        }
        insert("INSERT INTO team_member (team_id, user_id, role, join_time) VALUES (?,?,?,?)",
                teamId, userId, role, joinTime);
    }

    private long recruitment(long teamId, Long competitionId, String position, List<String> skills, String description,
                             int needed, String status, LocalDateTime publishTime, LocalDateTime deadline,
                             LocalDateTime notifyTime) {
        long id = insert("INSERT INTO recruitment (team_id, competition_id, position_name, skill_requirements, "
                        + "job_description, needed_number, current_number, status, publish_time, deadline, notify_time) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                teamId, competitionId, position, JsonUtils.write(skills), description, needed, 0,
                status, publishTime, deadline, notifyTime);
        ensureQuestion(id);
        return id;
    }

    /** 演示岗位至少保留一道测评题,避免全新库申请被“岗位未出题”拦截 */
    private void ensureQuestion(long recruitmentId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM skill_question WHERE recruitment_id = ?", Integer.class, recruitmentId);
        if (count != null && count > 0) {
            return;
        }
        jdbc.update("INSERT INTO skill_question (tag_id, recruitment_id, question_type, question, " +
                        "option_a, option_b, option_c, option_d, correct_option, difficulty, explanation) " +
                        "VALUES (NULL, ?, 'CHOICE', '该岗位最基础的要求是?', '具备岗位所需的基础技能', " +
                        "'无需任何技能', '只负责开会', '只做文档排版', 'A', 1, '用于演示的基础测评题')",
                recruitmentId);
    }

    private long project(String name, String type, Long competitionId, Long teamId, Long creatorId, String status,
                         String description, LocalDate startDate, LocalDate endDate, LocalDateTime createTime) {
        return insert("INSERT INTO project (name, type, competition_id, description, start_date, end_date, status, "
                        + "creator_id, team_id, create_time) VALUES (?,?,?,?,?,?,?,?,?,?)",
                name, type, competitionId, description, startDate, endDate, status, creatorId, teamId, createTime);
    }

    private long milestone(long projectId, String name, String description, LocalDateTime deadline,
                           String status, int orderNum) {
        return insert("INSERT INTO milestone (project_id, name, description, deadline, status, order_num) "
                        + "VALUES (?,?,?,?,?,?)",
                projectId, name, description, deadline, status, orderNum);
    }

    private void task(long projectId, Long milestoneId, Long assigneeId, String title, String description, String outcome,
                      String status, int priority, LocalDateTime deadline, LocalDateTime startTime,
                      LocalDateTime completeTime) {
        insert("INSERT INTO task (project_id, milestone_id, assignee_id, title, description, outcome, status, "
                        + "priority, deadline, start_time, complete_time) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                projectId, milestoneId, assigneeId, title, description, outcome, status, priority,
                deadline, startTime, completeTime);
    }

    private void application(long recruitmentId, long userId, long teamId, String selfIntro, String portfolioUrl,
                             String status, String rejectReason, LocalDateTime applyTime) {
        LocalDateTime handleTime = "PENDING".equals(status) || "WAITLIST".equals(status)
                ? null : applyTime.plusDays(1);
        insert("INSERT INTO application (recruitment_id, user_id, team_id, self_intro, portfolio_url, "
                        + "attachment_name, attachment_path, status, reject_reason, apply_time, handle_time) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                recruitmentId, userId, teamId, selfIntro, portfolioUrl, null, null, status, rejectReason,
                applyTime, handleTime);
    }

    private void invitation(long teamId, long userId, Long recruitmentId, String message, String status,
                            LocalDateTime expireTime, LocalDateTime inviteTime, LocalDateTime responseTime) {
        insert("INSERT INTO invitation (team_id, user_id, recruitment_id, message, status, expire_time, "
                        + "invite_time, response_time) VALUES (?,?,?,?,?,?,?,?)",
                teamId, userId, recruitmentId, message, status, expireTime, inviteTime, responseTime);
    }

    private void feedback(long projectId, long teacherId, int score, String content, String suggestion,
                          LocalDateTime createTime) {
        insert("INSERT INTO teacher_feedback (project_id, teacher_id, score, content, suggestion, create_time) "
                        + "VALUES (?,?,?,?,?,?)",
                projectId, teacherId, score, content, suggestion, createTime);
    }

    private void achievement(long projectId, long teamId, long uploaderId, String name, String category,
                             String description, String status, String reviewNote, Long reviewerId,
                             LocalDateTime reviewTime, LocalDateTime createTime) {
        insert("INSERT INTO achievement (project_id, team_id, uploader_id, name, category, description, file_name, "
                        + "file_path, file_size, download_count, status, review_note, reviewer_id, review_time, create_time) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                projectId, teamId, uploaderId, name, category, description, null, null, 0, 0, status,
                reviewNote, reviewerId, reviewTime, createTime);
    }

    private void notification(long userId, String type, String title, String content, int read, LocalDateTime createTime) {
        insert("INSERT INTO notification (user_id, type, title, content, is_read, create_time) VALUES (?,?,?,?,?,?)",
                userId, type, title, content, read, createTime);
    }

    private void contentReport(String targetType, Long targetId, String targetName, String reason, String detail,
                               long reporterId, String status, String handleNote, Long auditorId,
                               LocalDateTime handleTime, LocalDateTime createTime) {
        insert("INSERT INTO content_report (target_type, target_id, target_name, reason, detail, reporter_id, "
                        + "status, handle_note, auditor_id, handle_time, create_time) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                targetType, targetId, targetName, reason, detail, reporterId, status, handleNote, auditorId,
                handleTime, createTime);
    }

    private void preference(long userId, long recruitmentId, int rankNo) {
        if (queryLong("SELECT id FROM match_preference WHERE user_id = ? AND recruitment_id = ?",
                userId, recruitmentId) != null) {
            return;
        }
        insert("INSERT INTO match_preference (user_id, recruitment_id, rank_no, create_time) VALUES (?,?,?,?)",
                userId, recruitmentId, rankNo, LocalDateTime.now().minusDays(3));
    }

    private void profile(String username, String intro, String exp, String award, int hours) {
        Long userId = uid(username);
        if (queryLong("SELECT id FROM ability_profile WHERE user_id = ?", userId) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        insert("INSERT INTO ability_profile (user_id, self_intro, project_exp, award_record, weekly_hours, "
                        + "create_time, update_time) VALUES (?,?,?,?,?,?,?)",
                userId, intro, exp, award, hours, now.minusDays(20), now);
    }

    private void tags(String username, String... tagNames) {
        Long userId = uid(username);
        for (String tagName : tagNames) {
            Long tagId = queryLong("SELECT id FROM skill_tag WHERE tag_name = ?", tagName);
            if (tagId == null) {
                continue;
            }
            if (queryLong("SELECT id FROM user_skill_tag WHERE user_id = ? AND tag_id = ?", userId, tagId) == null) {
                insert("INSERT INTO user_skill_tag (user_id, tag_id, create_time) VALUES (?,?,?)",
                        userId, tagId, LocalDateTime.now().minusDays(20));
            }
        }
    }

    private void ensureTag(String username, String tagName) {
        Long userId = queryLong("SELECT id FROM `user` WHERE username = ?", username);
        Long tagId = queryLong("SELECT id FROM skill_tag WHERE tag_name = ?", tagName);
        if (userId == null || tagId == null) {
            return;
        }
        if (queryLong("SELECT id FROM user_skill_tag WHERE user_id = ? AND tag_id = ?", userId, tagId) == null) {
            insert("INSERT INTO user_skill_tag (user_id, tag_id, create_time) VALUES (?,?,?)",
                    userId, tagId, LocalDateTime.now().minusDays(10));
        }
    }

    private void seedQuestions() {
        String[][] rows = {
                {"Java", "Java 中 String 属于哪种类型?", "基本类型", "引用类型", "数组", "接口", "B", "1", "String 是 final 修饰的引用类型"},
                {"Java", "HashMap 的默认初始容量是多少?", "8", "16", "32", "64", "B", "1", "默认容量 16,负载因子 0.75"},
                {"Java", "实现接口使用的关键字是?", "extends", "implements", "super", "abstract", "B", "1", "类通过 implements 实现接口"},
                {"MySQL", "查询结果去重应使用哪个关键字?", "DISTINCT", "UNIQUE", "GROUP", "FILTER", "A", "1", "DISTINCT 对结果集去重"},
                {"MySQL", "InnoDB 的默认事务隔离级别是?", "读未提交", "读已提交", "可重复读", "串行化", "C", "2", "InnoDB 默认可重复读,通过 MVCC 实现"},
                {"MySQL", "为加速 WHERE 条件列查询通常应创建?", "视图", "索引", "触发器", "存储过程", "B", "1", "索引能减少扫描行数"},
                {"Spring Boot", "Spring Boot 启动类通常使用的注解是?", "@SpringBootApplication", "@EnableWebMvc", "@ComponentScan", "@ConfigurationProperties", "A", "1", "该注解组合了配置、自动装配与扫描"},
                {"Spring Boot", "读取配置文件单个属性最直接的注解是?", "@Value", "@Autowired", "@RequestMapping", "@Repository", "A", "1", "@Value 可直接注入配置项"},
                {"Spring Boot", "Spring Boot 默认内嵌的 Web 容器是?", "Tomcat", "Jetty", "Undertow", "Netty", "A", "2", "spring-boot-starter-web 默认使用 Tomcat"},
                {"C++", "C++ 多态在运行期通常依赖什么实现?", "模板", "虚函数表", "智能指针", "引用计数", "B", "2", "虚函数通过虚函数表完成动态绑定"},
                {"C++", "std::vector 扩容时容量通常如何变化?", "固定加 1", "按约 2 倍增长", "固定加 10", "不扩容", "B", "2", "常见实现按倍数扩容以减少拷贝次数"},
                {"C++", "下列哪项可自动管理堆内存生命周期?", "new", "delete", "std::unique_ptr", "malloc", "C", "1", "智能指针通过 RAII 自动释放资源"},
                {"算法设计", "快速排序的平均时间复杂度是?", "O(n)", "O(nlogn)", "O(n^2)", "O(logn)", "B", "1", "平均情况为 O(nlogn)"},
                {"算法设计", "广度优先搜索通常使用哪种数据结构?", "栈", "队列", "堆", "哈希表", "B", "1", "BFS 按层扩展,使用队列"},
                {"算法设计", "适合用动态规划求解的问题通常具备?", "随机性", "最优子结构", "无重叠子问题", "线性结构", "B", "2", "最优子结构与重叠子问题是 DP 的前提"},
                {"数据分析", "衡量数据离散程度最常用的指标是?", "均值", "标准差", "中位数", "众数", "B", "1", "标准差反映数据波动大小"},
                {"数据分析", "用于衡量两个变量线性相关程度的是?", "相关系数", "卡方检验", "t 检验", "方差分析", "A", "1", "皮尔逊相关系数衡量线性相关性"},
                {"数据分析", "下列哪项不属于常见的缺失值处理方式?", "删除记录", "均值填充", "插值补全", "增加样本量", "D", "1", "增加样本量并不能处理已有缺失值"},
                {"UI设计", "界面设计中「对比」的主要作用是?", "建立信息层级", "减少留白", "提高饱和度", "统一字体", "A", "1", "对比用于区分主次与引导注意力"},
                {"UI设计", "移动端可点击区域的最小推荐尺寸约为?", "24px", "44px", "64px", "80px", "B", "1", "44px 左右能保证较好的点击体验"},
                {"UI设计", "设计稿交接时最需要标明的是?", "色号与间距", "后端代码", "数据库表", "服务器配置", "A", "1", "色值、字号与间距是还原设计的关键"},
                {"项目管理", "敏捷开发中常见的迭代周期是?", "1-4 周", "半年", "1 年", "3 年", "A", "1", "短迭代便于快速反馈与调整"},
                {"项目管理", "风险管理的首要步骤是?", "转移风险", "识别风险", "接受风险", "忽略风险", "B", "1", "先识别才能评估与应对"},
                {"项目管理", "甘特图主要用于?", "展示进度计划", "绘制系统架构", "统计代码行数", "管理数据库", "A", "1", "甘特图直观展示任务时间安排"}
        };
        for (String[] row : rows) {
            Long tagId = queryLong("SELECT id FROM skill_tag WHERE tag_name = ?", row[0]);
            if (tagId == null) {
                continue;
            }
            insert("INSERT INTO skill_question (tag_id, question, option_a, option_b, option_c, option_d, "
                            + "correct_option, difficulty, explanation) VALUES (?,?,?,?,?,?,?,?,?)",
                    tagId, row[1], row[2], row[3], row[4], row[5], row[6], Integer.parseInt(row[7]), row[8]);
        }
    }

    private void assessment(long userId, long recruitmentId, String tag1, String tag2, int correctCount,
                            LocalDateTime startTime) {
        if (queryLong("SELECT id FROM assessment WHERE user_id = ? AND recruitment_id = ?", userId, recruitmentId) != null) {
            return;
        }
        List<Map<String, Object>> pool = new ArrayList<>(jdbc.queryForList(
                "SELECT q.id, q.correct_option FROM skill_question q JOIN skill_tag t ON t.id = q.tag_id "
                        + "WHERE t.tag_name IN (?, ?) ORDER BY q.id", tag1, tag2));
        if (pool.size() < 5) {
            for (Map<String, Object> row : jdbc.queryForList("SELECT id, correct_option FROM skill_question ORDER BY id")) {
                long id = ((Number) value(row, "id")).longValue();
                boolean exists = pool.stream().anyMatch(item -> ((Number) value(item, "id")).longValue() == id);
                if (!exists) {
                    pool.add(row);
                }
                if (pool.size() >= 5) {
                    break;
                }
            }
        }
        if (pool.size() < 5) {
            return;
        }
        List<Map<String, Object>> picked = pool.subList(0, 5);
        String ids = picked.stream().map(item -> String.valueOf(((Number) value(item, "id")).longValue()))
                .reduce((a, b) -> a + "," + b).orElse("");
        long assessmentId = insert("INSERT INTO assessment (user_id, recruitment_id, question_ids, total_questions, "
                        + "correct_count, score, status, start_time, submit_time) VALUES (?,?,?,?,?,?,?,?,?)",
                userId, recruitmentId, ids, 5, correctCount, BigDecimal.valueOf(correctCount * 20.0),
                "SUBMITTED", startTime, startTime.plusMinutes(6));
        for (int i = 0; i < picked.size(); i++) {
            String correctOption = String.valueOf(value(picked.get(i), "correct_option"));
            boolean correct = i < correctCount;
            String chosen = correct ? correctOption : ("A".equals(correctOption) ? "B" : "A");
            insert("INSERT INTO assessment_answer (assessment_id, question_id, chosen_option, correct) "
                            + "VALUES (?,?,?,?)",
                    assessmentId, ((Number) value(picked.get(i), "id")).longValue(), chosen, correct ? 1 : 0);
        }
    }

    // ================= 基础查询/插入工具 =================

    private long insert(String sql, Object... args) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps;
        }, keyHolder);
        Number key = generatedKey(keyHolder);
        if (key == null) {
            throw new IllegalStateException("插入数据未返回主键");
        }
        return key.longValue();
    }

    /**
     * 取出自增主键。
     *
     * <p>MySQL 驱动只返回 {@code id} 一列,而 H2(内存库备选方案)会把整行列都放进 key 列表,
     * 直接调用 {@code getKey()} 会抛出「只能用于单列」的异常,因此这里按列名优先取 {@code id},
     * 取不到再退回第一列。
     */
    private Number generatedKey(KeyHolder keyHolder) {
        List<Map<String, Object>> keys = keyHolder.getKeyList();
        if (keys == null || keys.isEmpty()) {
            Map<String, Object> single = keyHolder.getKeys();
            if (single == null || single.isEmpty()) {
                return null;
            }
            keys = List.of(single);
        }
        for (Map<String, Object> row : keys) {
            Object id = value(row, "id");
            if (id instanceof Number number) {
                return number;
            }
        }
        for (Map<String, Object> row : keys) {
            for (Object candidate : row.values()) {
                if (candidate instanceof Number number) {
                    return number;
                }
            }
        }
        return null;
    }

    private Long queryLong(String sql, Object... args) {
        List<Long> list = jdbc.queryForList(sql, Long.class, args);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 兼容不同数据库驱动返回的列名大小写 */
    private Object value(Map<String, Object> row, String column) {
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(column)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private Long uid(String username) {
        Long id = queryLong("SELECT id FROM `user` WHERE username = ?", username);
        if (id == null) {
            throw new IllegalStateException("演示账号不存在: " + username);
        }
        return id;
    }
}
