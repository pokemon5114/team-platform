package com.competition.team.config;

import com.competition.team.dto.request.KnowledgeDocumentRequest;
import com.competition.team.service.interfaces.KnowledgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 知识库为空时写入平台使用说明,保证 AI 助手开箱即用。
 * 只在新库首次启动时执行,不会覆盖或删除管理员后续维护的文档。
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class KnowledgeDataInitializer implements ApplicationRunner {

    private record Seed(String title, String category, String content) {
    }

    private static final List<Seed> SEEDS = List.of(
            new Seed("平台使用指南：从注册到组队", "平台指南", """
                    《高校双向组队与项目过程管理平台》面向学生、团队负责人、指导教师与管理员。

                    一、账号与档案
                    注册并登录后，在“个人中心”完善姓名、学院、年级、联系方式，以及能力档案（方向、每周可投入时间、竞赛偏好）。
                    技能标签分为平台标签库与学生自选标签，标签会参与候选人推荐与岗位要求匹配，建议尽量填写完整。

                    二、浏览竞赛与团队
                    在“竞赛中心”查看竞赛卡片、时间轴、赛季与类别，可直接从竞赛进入团队广场并自动带上竞赛筛选。
                    在“团队广场”按关键词、招募状态、团队类型与竞赛类别筛选团队，查看团队详情、成员与开放岗位。

                    三、申请与邀请
                    在“招募大厅”查看岗位要求、剩余名额与匹配度；系统会先做申请资格预检，提示技能覆盖率与缺口。
                    学生可填报最多 5 个双向志愿，顺序即优先级；也可接受队长发出的入队邀请。
                    队长在团队详情审核申请，可通过、拒绝或转入候补。

                    四、项目协作与成果
                    加入团队后可进入“项目管理”，维护里程碑、任务看板与项目群聊，按周提交周报。
                    项目产出可在“成果中心”登记，关联竞赛、里程碑、奖项与贡献人，并提交教师或管理员审核。
                    """),

            new Seed("竞赛报名与截止规则", "竞赛规则", """
                    一、报名窗口
                    每项竞赛都有报名开始时间与报名截止时间。未开始或已截止的竞赛不能创建新团队。
                    竞赛处于报名期内时，团队可正常发布岗位、接收申请。

                    二、截止后的自动处理
                    报名截止后，系统会自动关闭该竞赛下仍处于“招募中”的团队与“开放”的岗位，
                    并将待处理申请置为已拒绝，同时向申请人发送站内通知。
                    该收尾任务由定时任务执行，应用启动时也会补跑一次。

                    三、展示规则
                    已截止的竞赛、已关闭的团队与岗位在前端统一折叠展示，可展开回顾，但不能再申请或发布。

                    四、团队规模
                    创建团队时需遵守竞赛允许的最大团队人数；满员后团队状态变为“已满员”，岗位申请按候补处理。
                    """),

            new Seed("招募岗位、能力测评与综合分", "平台指南", """
                    一、岗位与出题
                    队长在团队下发布招募岗位，填写岗位名称、技能要求、招聘人数与截止时间。
                    岗位必须至少有一道测评题才会进入招募大厅并被允许申请。

                    二、测评门槛
                    岗位支持三种测评门槛：
                    REQUIRED 必测：申请前必须完成该岗位测评；
                    OPTIONAL 选测：不强制测评，成绩仅作为综合分参考；
                    AFTER_APPLY 先申请后测：可先提交申请，队长审核通过前必须完成测评。

                    三、综合分
                    综合分默认 = 0.6 × 人岗匹配分 + 0.4 × 岗位测评成绩，权重可在管理后台“规则配置”中调整。
                    匹配分由技能 50%、方向 20%、时间 15%、竞赛类型 15% 组成。
                    候选人推荐、申请资格预检与候补递补共用同一套综合分。

                    四、候补与占坑
                    岗位名额满后，新申请进入候补；名额释放时按配置的顺序（综合分优先或申请先后）自动递补并通知。
                    平台可限制一名学生同时在队数量、被拒后再次申请的冷却时长，以及待审核申请的超时关闭时间。
                    """),

            new Seed("项目过程管理、风险预警与成果登记", "项目管理", """
                    一、里程碑与任务
                    在项目详情中创建里程碑并维护状态；任务看板支持创建、指派、认领、完成，任务可设置依赖关系。
                    队长与项目成员可在“我的待办”集中查看本人任务。

                    二、周报
                    项目成员按周提交周报，队长汇总后提交周总结，指导教师可批阅并给出反馈。

                    三、风险预警
                    系统根据任务逾期、里程碑延期、进度偏差等信号计算项目风险等级（LOW / MEDIUM / HIGH）。
                    风险为 HIGH 时，每日巡检会通知项目创建者与团队负责人，项目列表与详情会展示风险标签。

                    四、成果登记与审核
                    成果可关联所属项目、团队、竞赛与里程碑，填写分类、说明、获奖级别、奖项名称、证书编号与获奖日期。
                    可添加成果贡献人及贡献说明，并上传附件。成果默认待审核，教师或管理员审核通过后进入成果库。
                    """)
    );

    private final KnowledgeService knowledgeService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (knowledgeService.stats().totalDocuments() > 0) {
                return;
            }
            for (Seed seed : SEEDS) {
                knowledgeService.create(null, new KnowledgeDocumentRequest(
                        seed.title(), seed.category(), seed.content(), "MANUAL", null));
            }
            log.info("知识库初始化完成，已写入 {} 篇平台使用说明", SEEDS.size());
        } catch (Exception e) {
            log.warn("知识库初始化跳过: {}", e.getMessage());
        }
    }
}
