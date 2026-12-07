package com.competition.team.config;

import com.competition.team.dto.request.*;
import com.competition.team.dto.response.AchievementView;
import com.competition.team.dto.response.ProjectResponse;
import com.competition.team.dto.response.TeamView;
import com.competition.team.entity.Competition;
import com.competition.team.entity.SkillTag;
import com.competition.team.entity.enums.CompetitionStatus;
import com.competition.team.repository.CompetitionRepository;
import com.competition.team.repository.SkillTagRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 启动时初始化演示业务数据(幂等:已存在团队则跳过)。
 * 全部通过业务 Service 层创建,保证人数、状态、通知等与真实操作一致。
 *
 * 场景:
 * - student001 张三:队长,团队「智创未来·AI二手交易平台」(互联网+),项目 4 里程碑 7 任务,
 *   一个招募岗已招满关闭,另一个岗位有待审核申请(赵六)
 * - student002 李四:张三团队成员(申请通过),另在孙七团队有 1 份待处理申请
 * - student003 王五:受张三邀请入队,项目内 2 个任务
 * - student004 赵六:1 份待审核申请 + 1 份被拒绝的申请
 * - student005 孙七:队长,「数学建模美赛集训队」+ 备赛项目,有 1 份待审核申请
 * - teacher01 王老师:毕业设计项目(文献调研 + 系统实现)
 */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class DemoDataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final SkillTagRepository skillTagRepository;
    private final TeamRepository teamRepository;
    private final CompetitionRepository competitionRepository;
    private final UserService userService;
    private final TeamService teamService;
    private final RecruitmentService recruitmentService;
    private final ApplicationService applicationService;
    private final InvitationService invitationService;
    private final ProjectService projectService;
    private final FeedbackService feedbackService;
    private final AchievementService achievementService;
    private final AuditService auditService;
    private final JdbcTemplate jdbc;

    /** 演示成果附件内容(纯文本,可直接下载) */
    private static final String DEMO_SRS = """
            # AI 二手交易平台 · 需求规格说明书 v1.2

            ## 1. 用户画像
            - 在校大学生:闲置物品多、追求快速成交与公平定价
            - 卖家:希望 3 分钟内完成发布,价格建议透明可解释

            ## 2. 核心用例(共 12 个,此处摘录 4 个)
            | 编号 | 用例 | 优先级 |
            | ---- | ---- | ---- |
            | UC-01 | 学生扫码登录并完善校园身份 | P0 |
            | UC-02 | 拍摄商品照片自动提取成色特征 | P0 |
            | UC-03 | AI 定价给出建议价与推荐区间 | P0 |
            | UC-04 | 交易完成后双方互评 | P1 |

            ## 3. 功能清单
            1. 校园身份认证
            2. 商品发布与图片管理
            3. AI 成色识别与定价建议
            4. 站内聊天与线下约见
            5. 评价与信用分

            ## 4. 非功能需求
            - 并发 500 用户下单场景下响应时间 < 300ms
            - 定价模型可解释性:输出特征权重,供用户调整
            """;

    private static final String DEMO_RESEARCH = """
            # 竞品调研报告与用户访谈纪要

            ## 一、竞品对比矩阵
            | 平台 | 定价方式 | 校园校验 | 评价体系 |
            | ---- | -------- | -------- | -------- |
            | 闲鱼 | 卖家自定价 | 无 | 芝麻信用 |
            | 转转 | 平台质检 | 无 | 平台担保 |
            | 校内二手群 | 群内议价 | 弱 | 无 |

            ## 二、用户访谈纪要(3 场)
            - 访谈对象 A(大三,卖过 6 件二手):痛点在于不会定价,希望有参考价。
            - 访谈对象 B(大二,买过 4 件):担心被骗,更看重当面交易与学号验证。
            - 访谈对象 C(研一,买过键盘):关注成色描述是否准确,图片不能代表实物。

            ## 三、结论
            差异化机会 = 校园身份可信 + AI 定价透明可解释 + 成色识别降低描述成本。
            """;

    private static final String DEMO_CODE = """
            # AI 智能定价原型代码 · 说明

            ## 目录结构
            ```
            pricing/
              train.py        # 成色特征 + 历史成交价回归训练
              inference.py    # 实时定价推理接口
              features.py     # 图像成色特征提取
            data/
              transactions.csv
            ```

            ## 模型
            - 特征:成色分、品类均值、品牌保值率、发布时长、季节因子
            - 算法:岭回归 + 品类分位数裁剪,输出建议价与 [P10, P90] 区间
            - 解释:每个特征权重随定价结果一并返回,前端以「为什么是这个价」展示

            ## 运行
            ```
            python -m pricing.train --data data/transactions.csv
            python -m pricing.inference --image sample.jpg
            ```
            """;

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (teamRepository.count(null, null, null, null, null) > 0) {
                return;
            }
            seed();
            log.info("演示业务数据初始化完成:2 个团队、3 个招募岗位、3 个项目、4 份申请、1 份邀请、"
                    + "1 条教师反馈、3 项成果、1 条待审核举报");
        } catch (Exception e) {
            log.warn("演示业务数据初始化失败(不影响系统正常使用): {}", e.getMessage(), e);
        }
    }

    private void seed() {
        Long s1 = uid("student001");
        Long s2 = uid("student002");
        Long s3 = uid("student003");
        Long s4 = uid("student004");
        Long s5 = uid("student005");
        Long teacher = uid("teacher01");
        Long compId = ensureOpenCompetition();

        seedProfilesAndTags(s1, s2, s3, s4, s5, teacher);

        // ---------- 团队一:张三的互联网+参赛队 ----------
        TeamView t1 = teamService.create(s1, new CreateTeamRequest(
                "智创未来·AI二手交易平台", "COMPETITION", compId, 5,
                "参加中国国际大学生创新大赛,做一个面向校园的 AI 智能定价二手交易平台,目标省一等奖。"));
        // 负责人绑定指导教师,教师端仅能看到该团队的进度与成果
        teamService.bindTeacher(s1, t1.getId(), teacher);

        var r1 = recruitmentService.create(s1, new CreateRecruitmentRequest(
                t1.getId(), compId, "前端开发", List.of("Vue.js", "JavaScript", "Git"),
                "负责交易平台 Web 端界面开发,需要熟悉 Vue3 生态,有实际项目经验优先。", 1, null, null));
        ensureQuestion(r1.getId());
        var r2 = recruitmentService.create(s1, new CreateRecruitmentRequest(
                t1.getId(), compId, "算法工程师", List.of("Python", "机器学习"),
                "负责商品智能定价算法的设计与实现,欢迎对机器学习感兴趣的同学加入。", 1, null,
                LocalDateTime.now().plusDays(45)));
        ensureQuestion(r2.getId());

        // 李四:申请前端岗 → 通过
        String r1Mode = relaxAssessment(r1.getId());
        var appLisi = applicationService.submit(s2, new ApplicationRequest(
                r1.getId(), "我是计算机学院大三的李四,用 Vue3 做过两个完整项目(校园跑腿、在线答题),熟悉组件化开发和 Git 协作,希望负责前端部分。",
                "https://gitee.com/demo/campus-errand", null, null));
        applicationService.review(s1, appLisi.getId(), new ReviewRequest(true, null));
        recruitmentService.close(s1, r1.getId()); // 前端岗招满关闭
        restoreAssessment(r1.getId(), r1Mode);

        // 王五:受张三邀请入队
        var inv = invitationService.send(s1, new InvitationRequest(
                t1.getId(), s3, r1.getId(), "看了你的能力档案,UI 设计和文档撰写正是我们需要的,一起参赛吧!"));
        invitationService.respond(s3, inv.getId(), new InvitationResponseRequest(true));

        // 赵六:申请算法岗 → 待审核(张三登录后可在团队里处理)
        String r2Mode = relaxAssessment(r2.getId());
        applicationService.submit(s4, new ApplicationRequest(
                r2.getId(), "数学学院转软件方向的赵六,打过两次校数学建模比赛,用 Python 做过房价预测的课设,对推荐算法很感兴趣。",
                "https://github.com/demo/house-price-prediction", null, null));
        restoreAssessment(r2.getId(), r2Mode);

        // ---------- 团队二:孙七的数学建模集训队 ----------
        TeamView t2 = teamService.create(s5, new CreateTeamRequest(
                "数学建模美赛集训队", "CUSTOM", null, 4,
                "备战 2027 年美国大学生数学建模竞赛,每周两次线上讨论,平时一起刷历年真题。"));

        var r3 = recruitmentService.create(s5, new CreateRecruitmentRequest(
                t2.getId(), null, "建模手/写作手", List.of("数学建模", "文档撰写", "Python"),
                "负责模型建立与论文撰写,有建模竞赛经验优先,能坚持每周集训。", 1, null,
                LocalDateTime.now().plusDays(30)));
        ensureQuestion(r3.getId());

        // 赵六被拒绝(展示拒绝状态与原因)
        String r3Mode = relaxAssessment(r3.getId());
        var appZhao = applicationService.submit(s4, new ApplicationRequest(
                r3.getId(), "想加入集训队一起打美赛,虽然还没有美赛经验,但学习热情很高。", null, null, null));
        applicationService.review(s5, appZhao.getId(), new ReviewRequest(false, "本轮优先考虑有建模竞赛经验的同学,欢迎下学期再来"));

        // 李四在孙七团队提交了待处理申请(历史演示数据:直接落库,跳过“同时在队上限”校验)
        jdbc.update("INSERT INTO application (recruitment_id, user_id, team_id, status, self_intro, apply_time) " +
                        "VALUES (?, ?, ?, 'PENDING', ?, CURRENT_TIMESTAMP)",
                r3.getId(), s2, t2.getId(), "想锻炼建模能力,负责过课程大作业的数据分析与文档撰写,可以承担写作手角色。");
        restoreAssessment(r3.getId(), r3Mode);

        // ---------- 项目一:张三团队的参赛项目 ----------
        var p1 = projectService.create(s1, new CreateProjectRequest(
                "基于AI的校园二手交易平台", "COMPETITION", compId,
                "面向校园场景的二手闲置交易平台,核心亮点是基于成色识别与历史成交数据的智能定价。",
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 12, 20), t1.getId()));

        var p1m1 = projectService.createMilestone(s1, p1.getId(), new CreateMilestoneRequest(
                "需求分析", "完成需求规格说明书与用户调研", LocalDateTime.of(2026, 8, 25, 23, 59, 59), 1));
        var p1m2 = projectService.createMilestone(s1, p1.getId(), new CreateMilestoneRequest(
                "系统设计", "架构图、数据库设计与 AI 定价方案", LocalDateTime.of(2026, 10, 20, 23, 59, 59), 2));
        var p1m3 = projectService.createMilestone(s1, p1.getId(), new CreateMilestoneRequest(
                "编码实现", "前后端功能开发与联调", LocalDateTime.of(2026, 11, 30, 23, 59, 59), 3));
        var p1m4 = projectService.createMilestone(s1, p1.getId(), new CreateMilestoneRequest(
                "测试与答辩", "系统测试、材料准备与路演答辩", LocalDateTime.of(2026, 12, 15, 23, 59, 59), 4));
        projectService.updateMilestone(s1, p1m1.getId(), new UpdateMilestoneRequest(null, null, null, "COMPLETED", null));
        projectService.updateMilestone(s1, p1m2.getId(), new UpdateMilestoneRequest(null, null, null, "IN_PROGRESS", null));

        var p1t1 = projectService.createTask(s1, p1.getId(), new CreateTaskRequest(
                "撰写需求规格说明书", "包含用户画像、核心用例与功能清单", p1m1.getId(), s2, null, 1, LocalDateTime.of(2026, 8, 20, 18, 0)));
        var p1t2 = projectService.createTask(s1, p1.getId(), new CreateTaskRequest(
                "用户调研与竞品分析", "调研闲鱼、转转及校内二手群,输出调研报告", p1m1.getId(), s3, null, 2, LocalDateTime.of(2026, 8, 22, 18, 0)));
        var p1t3 = projectService.createTask(s1, p1.getId(), new CreateTaskRequest(
                "绘制系统架构图", "微服务划分、技术选型与部署方案", p1m2.getId(), s1, null, 1, LocalDateTime.of(2026, 10, 18, 18, 0)));
        var p1t4 = projectService.createTask(s1, p1.getId(), new CreateTaskRequest(
                "数据库表结构设计", "用户、商品、订单、定价记录等核心表", p1m2.getId(), s2, null, 2, LocalDateTime.of(2026, 10, 22, 18, 0)));
        var p1t5 = projectService.createTask(s1, p1.getId(), new CreateTaskRequest(
                "AI智能定价模型原型验证", "基于成色特征与历史成交价回归,输出可运行原型", p1m2.getId(), null, null, 1, LocalDateTime.of(2026, 10, 30, 18, 0)));
        projectService.createTask(s1, p1.getId(), new CreateTaskRequest(
                "前端页面原型与组件库搭建", "基于 Element Plus 搭建交易主流程页面", p1m3.getId(), s2, null, 2, LocalDateTime.of(2026, 11, 20, 18, 0)));
        projectService.createTask(s1, p1.getId(), new CreateTaskRequest(
                "答辩PPT与演示视频框架", "按创新性、技术方案、商业价值组织材料", p1m4.getId(), s3, null, 3, LocalDateTime.of(2026, 12, 10, 18, 0)));
        projectService.updateTask(s1, p1t1.getId(), new UpdateTaskRequest(null, null,
                "完成需求规格说明书 v1.2,覆盖 12 个核心用例,已通过团队内部评审并归档。",
                null, null, null, null, "DONE"));
        projectService.updateTask(s1, p1t2.getId(), new UpdateTaskRequest(null, null,
                "完成 3 份用户访谈纪要与竞品对比矩阵,结论已同步到需求文档。",
                null, null, null, null, "DONE"));
        projectService.updateTask(s1, p1t3.getId(), new UpdateTaskRequest(null, null, null, null, null, null, null, "IN_PROGRESS"));
        projectService.updateTask(s1, p1t4.getId(), new UpdateTaskRequest(null, null, null, null, null, null, null, "IN_PROGRESS"));

        // ---------- 项目二:孙七团队的备赛项目 ----------
        var p2 = projectService.create(s5, new CreateProjectRequest(
                "美赛备赛计划:D题共享单车调度", "CUSTOM", null,
                "以 2023 年美赛 D 题为原型做全真模拟,产出完整论文一篇。",
                LocalDate.of(2026, 10, 10), LocalDate.of(2027, 2, 1), t2.getId()));
        var p2m1 = projectService.createMilestone(s5, p2.getId(), new CreateMilestoneRequest(
                "组队与选题", "确定队员分工与选题方向", LocalDateTime.of(2026, 11, 5, 23, 59, 59), 1));
        var p2m2 = projectService.createMilestone(s5, p2.getId(), new CreateMilestoneRequest(
                "模型构建与论文撰写", "完成模型、求解与 25 页论文", LocalDateTime.of(2027, 1, 25, 23, 59, 59), 2));
        projectService.updateMilestone(s5, p2m1.getId(), new UpdateMilestoneRequest(null, null, null, "IN_PROGRESS", null));
        var p2t1 = projectService.createTask(s5, p2.getId(), new CreateTaskRequest(
                "研读近三年美赛优秀论文", "重点研究 O 奖论文的建模思路与写作结构", p2m1.getId(), s5, null, 2, LocalDateTime.of(2026, 11, 2, 20, 0)));
        projectService.createTask(s5, p2.getId(), new CreateTaskRequest(
                "确定选题与建模框架", "对比调度类赛题常用模型,选定图论+优化方案", p2m1.getId(), null, null, 1, LocalDateTime.of(2026, 11, 5, 20, 0)));
        projectService.updateTask(s5, p2t1.getId(), new UpdateTaskRequest(null, null, null, null, null, null, null, "IN_PROGRESS"));

        // ---------- 项目三:王老师的毕业设计(历史数据直接落库,保留教师创建项目的演示形态) ----------
        jdbc.update("INSERT INTO project (name, type, competition_id, description, start_date, end_date, " +
                        "status, creator_id, team_id) VALUES (?, 'CUSTOM', NULL, ?, ?, ?, 'PLANNING', ?, NULL)",
                "毕业设计:基于协同过滤的课程推荐系统",
                "指导毕设课题,目标完成 Item-CF 与矩阵因子分解两版推荐模型并做对比实验。",
                LocalDate.of(2026, 9, 10), LocalDate.of(2027, 5, 30), teacher);
        Long p3Id = queryLong("SELECT id FROM project WHERE name = ? ORDER BY id DESC LIMIT 1",
                "毕业设计:基于协同过滤的课程推荐系统");
        jdbc.update("INSERT INTO milestone (project_id, name, description, deadline, status, order_num) " +
                        "VALUES (?, '文献调研', ?, ?, 'IN_PROGRESS', 1)",
                p3Id, "精读经典论文,完成文献综述", LocalDateTime.now().plusDays(10));
        Long p3m1 = queryLong("SELECT id FROM milestone WHERE project_id = ? AND name = '文献调研'", p3Id);
        jdbc.update("INSERT INTO milestone (project_id, name, description, deadline, status, order_num) " +
                        "VALUES (?, '系统设计与实现', ?, ?, 'PENDING', 2)",
                p3Id, "完成推荐服务与评估实验", LocalDateTime.now().plusDays(60));
        jdbc.update("INSERT INTO task (project_id, milestone_id, assignee_id, title, description, status, " +
                        "priority, deadline) VALUES (?, ?, ?, '精读20篇协同过滤经典论文', ?, 'IN_PROGRESS', 1, ?)",
                p3Id, p3m1, teacher, "覆盖 Memory-based 与 Model-based 两条主线", LocalDateTime.now().plusDays(5));
        jdbc.update("INSERT INTO task (project_id, milestone_id, assignee_id, title, description, status, " +
                        "priority, deadline) VALUES (?, ?, ?, '整理文献综述初稿', ?, 'TODO', 2, ?)",
                p3Id, p3m1, teacher, "按技术路线分类归纳,标注可改进点", LocalDateTime.now().plusDays(8));

        // ---------- 教师反馈 / 成果 / 内容举报 ----------
        seedFeedbackAndAchievements(teacher, s1, s3, p1, t1);
    }

    /** 教师反馈、成果产出与待处理举报,让新模块开箱即有数据 */
    private void seedFeedbackAndAchievements(Long teacher, Long s1, Long s3, ProjectResponse project, TeamView team) {
        feedbackService.create(teacher, project.getId(), new CreateFeedbackRequest(
                "项目整体推进节奏良好,需求调研阶段扎实,AI 定价的差异化亮点比较突出。建议下一阶段补充真实交易数据样本,把定价模型的可解释性写进答辩材料。",
                "补充 1000 条以上真实成交记录,并对模型输出增加可解释性说明。", 4));

        AchievementView doc = achievementService.create(s1, new CreateAchievementRequest(
                "需求规格说明书 v1.2", "DOCUMENT",
                "包含用户画像、12 个核心用例与功能清单,已通过团队评审。", project.getId(),
                null, null, null, null, null, null, null));
        achievementService.uploadFile(s1, doc.getId(), "需求规格说明书 v1.2.md", DEMO_SRS.getBytes(StandardCharsets.UTF_8));

        AchievementView research = achievementService.create(s3, new CreateAchievementRequest(
                "竞品调研报告与用户访谈纪要", "DOCUMENT",
                "调研闲鱼、转转与校内二手群,输出 3 份访谈纪要与竞品对比矩阵。", project.getId(),
                null, null, null, null, null, null, null));
        achievementService.uploadFile(s3, research.getId(), "竞品调研报告.md", DEMO_RESEARCH.getBytes(StandardCharsets.UTF_8));

        AchievementView code = achievementService.create(s1, new CreateAchievementRequest(
                "AI 智能定价原型代码", "CODE",
                "基于成色特征与历史成交价的回归原型,含训练脚本与推理接口。", project.getId(),
                null, null, null, null, null, null, null));
        achievementService.uploadFile(s1, code.getId(), "AI智能定价原型说明.md", DEMO_CODE.getBytes(StandardCharsets.UTF_8));

        // 教师审核:两份通过,保留一份待审核供演示
        achievementService.review(teacher, doc.getId(), true, "内容完整,用例与需求一致,同意归档。");
        achievementService.review(teacher, code.getId(), true, "原型可运行,建议补充模型评估指标。");

        // 一条待处理的举报,供管理员在后台审核
        auditService.report(s3, new CreateReportRequest(
                "TEAM", String.valueOf(team.getId()), team.getName(),
                "信息不实", "团队简介里写的项目方向与实际不符,希望核实一下。"));
    }

    /** 能力档案与技能标签,让「为我推荐」有内容可算 */
    private void seedProfilesAndTags(Long s1, Long s2, Long s3, Long s4, Long s5, Long teacher) {
        profile(s1, "计算机学院大三,两次获校程序设计竞赛二等奖,擅长后端与项目管理。",
                "大二完成校园跑腿小程序(500+ 用户);大三上带队开发在线答题系统。",
                "校程序设计竞赛二等奖 ×2;院优秀学生干部", 20);
        tags(s1, "Java", "Spring Boot", "MySQL", "项目管理");

        profile(s2, "喜欢写界面,追求交互细节,Vue3 深度使用者。",
                "校园跑腿小程序前端负责人;在线答题系统前端独立开发。",
                "校网页设计大赛一等奖", 18);
        tags(s2, "Vue.js", "JavaScript", "Git", "文档撰写");

        profile(s3, "软件学院大二,主攻 UI 设计与文档,也会写点前端。",
                "为 3 个学生项目提供过 UI 设计;负责过 2 份竞赛申报书撰写。",
                "院海报设计大赛一等奖", 15);
        tags(s3, "UI设计", "Vue.js", "文档撰写");

        profile(s4, "数学学院转软件方向,对机器学习与推荐算法感兴趣。",
                "课程设计:基于回归的房价预测;参加两次校数学建模比赛。",
                "校数学建模比赛三等奖", 22);
        tags(s4, "Python", "机器学习", "数据分析");

        profile(s5, "数学学院大三,两次参加全国大学生数学建模竞赛,负责建模与编程。",
                "全国大学生数学建模竞赛省二等奖;美赛 H 奖。",
                "全国大学生数学建模竞赛省二等奖;美赛 H 奖", 25);
        tags(s5, "数学建模", "Python", "算法设计");
    }

    private Long uid(String username) {
        return userRepository.findByUsername(username).getId();
    }

    /** 演示团队必须关联一个当前可报名的竞赛;历史数据里的竞赛可能已截止,此时补建一个开放中的竞赛。 */
    private Long ensureOpenCompetition() {
        LocalDateTime now = LocalDateTime.now();
        return competitionRepository.findAll().stream()
                .filter(c -> c.getStatus() == CompetitionStatus.PUBLISHED)
                .filter(c -> c.getSignUpStart() == null || !now.isBefore(c.getSignUpStart()))
                .filter(c -> c.getSignUpEnd() == null || !now.isAfter(c.getSignUpEnd()))
                .map(Competition::getId)
                .findFirst()
                .orElseGet(() -> {
                    Competition c = new Competition();
                    c.setName("校园创新实践挑战赛");
                    c.setSeason(String.valueOf(now.getYear()));
                    c.setCategory("创新创业");
                    c.setDescription("面向全校学生的创新创业实践竞赛,用于演示竞赛组队与项目管理流程。");
                    c.setSignUpStart(now.minusDays(7));
                    c.setSignUpEnd(now.plusMonths(6));
                    c.setMaxTeamSize(5);
                    c.setStatus(CompetitionStatus.PUBLISHED);
                    competitionRepository.insert(c);
                    return c.getId();
                });
    }

    private void profile(Long userId, String intro, String exp, String award, int hours) {
        userService.updateProfile(userId, new AbilityProfileRequest(intro, exp, award, hours));
    }

    private void tags(Long userId, String... tagNames) {
        for (String name : tagNames) {
            SkillTag tag = skillTagRepository.findByTagName(name);
            if (tag != null) {
                userService.addTag(userId, new SkillTagRequest(tag.getId(), null, null));
            }
        }
    }

    /** 演示岗位至少保留一道测评题,避免全新库申请被“岗位未出题”拦截 */
    private void ensureQuestion(Long recruitmentId) {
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

    /** 初始化演示申请时临时放宽测评门槛,提交后恢复 */
    private String relaxAssessment(Long recruitmentId) {
        String mode = jdbc.queryForObject(
                "SELECT assessment_mode FROM recruitment WHERE id = ?", String.class, recruitmentId);
        jdbc.update("UPDATE recruitment SET assessment_mode = 'OPTIONAL' WHERE id = ?", recruitmentId);
        return mode;
    }

    private void restoreAssessment(Long recruitmentId, String mode) {
        if (mode != null) {
            jdbc.update("UPDATE recruitment SET assessment_mode = ? WHERE id = ?", mode, recruitmentId);
        }
    }

    private Long queryLong(String sql, Object... args) {
        List<Long> values = jdbc.queryForList(sql, Long.class, args);
        return values.isEmpty() ? null : values.get(0);
    }
}
