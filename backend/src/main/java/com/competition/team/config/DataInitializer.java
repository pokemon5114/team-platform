package com.competition.team.config;

import com.competition.team.dto.request.RegisterRequest;
import com.competition.team.entity.Competition;
import com.competition.team.entity.SkillQuestion;
import com.competition.team.entity.SkillTag;
import com.competition.team.entity.enums.CompetitionStatus;
import com.competition.team.repository.CompetitionRepository;
import com.competition.team.repository.SkillQuestionRepository;
import com.competition.team.repository.SkillTagRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 启动时初始化演示账号(幂等:已存在则跳过)
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final UserService userService;
    private final UserRepository userRepository;
    private final SkillTagRepository skillTagRepository;
    private final SkillQuestionRepository skillQuestionRepository;
    private final CompetitionRepository competitionRepository;

    @Override
    public void run(ApplicationArguments args) {
        seedCompetitions();
        if (skillTagRepository.findAll().isEmpty()) {
            String[][] tags = {
                    {"Java", "语言"}, {"Python", "语言"}, {"C++", "语言"}, {"JavaScript", "语言"},
                    {"Vue.js", "技术"}, {"Spring Boot", "技术"}, {"MySQL", "技术"}, {"机器学习", "技术"},
                    {"数据分析", "技术"}, {"UI设计", "其他"}, {"Git", "工具"}, {"项目管理", "其他"},
                    {"数学建模", "技术"}, {"算法设计", "技术"}, {"文档撰写", "其他"}
            };
            for (String[] t : tags) {
                SkillTag tag = new SkillTag();
                tag.setTagName(t[0]);
                tag.setCategory(t[1]);
                skillTagRepository.insert(tag);
            }
        }
        createIfAbsent("admin", "admin123", "系统管理员", "A0001", "信息中心", null);
        createIfAbsent("teacher01", "teacher123", "王老师", "T2001", "计算机学院", null);
        createIfAbsent("student001", "student123", "张三", "2024001001", "计算机学院", 3);
        createIfAbsent("student002", "student123", "李四", "2024001002", "计算机学院", 3);
        createIfAbsent("student003", "student123", "王五", "2024001003", "软件学院", 2);
        createIfAbsent("student004", "student123", "赵六", "2024001004", "计算机学院", 4);
        createIfAbsent("student005", "student123", "孙七", "2024001005", "数学学院", 3);
        seedQuestions();
        // 公开注册只会创建学生账号,这里修正演示账号的角色
        promote("teacher01", com.competition.team.entity.enums.UserRole.TEACHER);
        promote("admin", com.competition.team.entity.enums.UserRole.ADMIN);
        log.info("演示账号初始化完成: student001~005, teacher01, admin(密码见 README)");
    }

    /** 技能测评题库:覆盖演示岗位涉及的技能标签,保证申请后可直接参加限时测评 */
    private void seedQuestions() {
        if (skillQuestionRepository.count() > 0) {
            return;
        }
        String[][] rows = {
                {"Vue.js", "Vue 3 中用于创建对象类型响应式数据的 API 是?", "ref", "reactive", "computed", "watch", "B", "1", "reactive 用于对象,ref 常用于基本类型"},
                {"Vue.js", "父组件向子组件传递数据,通常使用?", "props", "emit", "provide", "inject", "A", "1", "props 向下传递,emit 向上通知"},
                {"Vue.js", "v-for 列表中推荐绑定哪个属性以提升渲染性能?", "index", ":key", "ref", "v-if", "B", "2", "稳定的 key 能帮助 Vue 复用节点"},
                {"JavaScript", "判断一个变量是否为数组,最可靠的方法是?", "typeof", "Array.isArray", "instanceof", "constructor", "B", "1", "Array.isArray 不受跨执行环境影响"},
                {"JavaScript", "Promise 中处理成功结果的方法是?", "then", "catch", "finally", "resolve", "A", "1", "then 接收 fulfilled 状态的值"},
                {"JavaScript", "使用 const 声明对象后,以下说法正确的是?", "不能修改属性", "可以修改属性但不能重新赋值", "对象完全不可变", "可以重新赋值", "B", "2", "const 约束的是绑定,不是对象内部状态"},
                {"Git", "查看当前工作区与暂存区状态的命令是?", "git log", "git status", "git diff", "git show", "B", "1", "git status 展示文件状态"},
                {"Git", "创建并切换到新分支的命令是?", "git branch dev", "git checkout -b dev", "git merge dev", "git clone dev", "B", "1", "checkout -b 等价于 branch + checkout"},
                {"Git", "撤销工作区中尚未暂存的文件修改,应使用?", "git reset --hard", "git checkout -- 文件名", "git rm 文件名", "git stash pop", "B", "2", "checkout -- 用版本库内容覆盖工作区"},
                {"Python", "表达式 [x*x for x in range(3)] 的结果是?", "[1, 4, 9]", "[0, 1, 4]", "[0, 1, 2]", "[1, 2, 3]", "B", "1", "range(3) 从 0 开始"},
                {"Python", "使用 with open(...) as f 读取文件的主要好处是?", "读取速度更快", "自动关闭文件", "自动编码转换", "支持二进制", "B", "1", "上下文管理器保证文件被关闭"},
                {"Python", "读取字典中可能不存在的键且不希望报错,应使用?", "d[key]", "d.get(key)", "d.pop(key)", "d[key] = None", "B", "2", "get 在键不存在时返回 None"},
                {"机器学习", "二分类任务中最常用的损失函数是?", "均方误差", "交叉熵", "Hinge Loss", "绝对值损失", "B", "1", "交叉熵适合概率输出"},
                {"机器学习", "下列哪种方法主要用于缓解过拟合?", "增加模型复杂度", "正则化", "增大学习率", "减少训练数据", "B", "1", "L1/L2 正则化限制模型复杂度"},
                {"机器学习", "划分训练集与测试集的主要目的是?", "加快训练速度", "评估模型泛化能力", "增加样本量", "减少特征维度", "B", "1", "测试集模拟未见数据"},
                {"数学建模", "层次分析法(AHP)的核心步骤是?", "构造判断矩阵并求权重", "随机采样", "梯度下降", "主成分旋转", "A", "2", "AHP 通过两两比较构造判断矩阵"},
                {"数学建模", "线性规划标准形式中,约束条件通常表示为?", "不等式", "等式", "微分方程", "概率约束", "B", "1", "标准形式通过松弛变量转为等式"},
                {"数学建模", "灵敏度分析的主要作用是?", "求解最优解", "分析参数变化对最优解的影响", "增加约束", "消除变量", "B", "2", "用于评估模型结论的稳健性"},
                {"文档撰写", "技术文档中使用图表的主要价值是?", "填充篇幅", "直观表达复杂信息", "降低写作难度", "替代正文", "B", "1", "图表能降低理解成本"},
                {"文档撰写", "引用他人观点或数据时应当?", "直接使用", "标注出处", "改写后不标注", "仅口头说明", "B", "1", "规范引用避免学术不端"},
                {"文档撰写", "报告摘要通常应包含?", "目录与附录", "目的、方法、结果与结论", "致谢", "参考文献", "B", "1", "摘要需高度概括全文"}
        };
        for (String[] row : rows) {
            SkillTag tag = skillTagRepository.findByTagName(row[0]);
            if (tag == null) {
                continue;
            }
            SkillQuestion question = new SkillQuestion();
            question.setTagId(tag.getId());
            question.setQuestion(row[1]);
            question.setOptionA(row[2]);
            question.setOptionB(row[3]);
            question.setOptionC(row[4]);
            question.setOptionD(row[5]);
            question.setCorrectOption(row[6]);
            question.setDifficulty(Integer.parseInt(row[7]));
            question.setExplanation(row[8]);
            skillQuestionRepository.insert(question);
        }
        log.info("技能测评题库初始化完成: {} 道题", rows.length);
    }

    private void seedCompetitions() {
        if (competitionRepository.findAll().isEmpty()) {
            competitionRepository.insert(competition("中国国际大学生创新大赛", "创新创业",
                    LocalDateTime.of(2026, 9, 1, 0, 0), LocalDateTime.of(2026, 12, 31, 23, 59), 5,
                    CompetitionStatus.PUBLISHED));
            competitionRepository.insert(competition("蓝桥杯全国软件和信息技术专业人才大赛", "程序设计",
                    LocalDateTime.of(2026, 10, 1, 0, 0), LocalDateTime.of(2027, 3, 31, 23, 59), 3,
                    CompetitionStatus.PUBLISHED));
            competitionRepository.insert(competition("全国大学生数学建模竞赛", "数学建模",
                    LocalDateTime.of(2026, 6, 1, 0, 0), LocalDateTime.of(2026, 9, 10, 23, 59), 3,
                    CompetitionStatus.OFFLINE));
            return;
        }
        // 兼容早期版本创建的占位竞赛
        competitionRepository.findAll().stream()
                .filter(c -> "示例竞赛(占位)".equals(c.getName()))
                .findFirst()
                .ifPresent(c -> {
                    c.setName("中国国际大学生创新大赛");
                    c.setSeason("2026");
                    c.setCategory("创新创业");
                    c.setSignUpStart(LocalDateTime.of(2026, 9, 1, 0, 0));
                    c.setSignUpEnd(LocalDateTime.of(2026, 12, 31, 23, 59));
                    c.setMaxTeamSize(5);
                    c.setStatus(CompetitionStatus.PUBLISHED);
                    competitionRepository.update(c);
                });
    }

    private Competition competition(String name, String category, LocalDateTime start, LocalDateTime end,
                                    int maxTeamSize, CompetitionStatus status) {
        Competition c = new Competition();
        c.setName(name);
        c.setSeason(start == null ? null : String.valueOf(start.getYear()));
        c.setCategory(category);
        c.setDescription("面向全校学生的" + category + "类竞赛");
        c.setSignUpStart(start);
        c.setSignUpEnd(end);
        c.setMaxTeamSize(maxTeamSize);
        c.setStatus(status);
        return c;
    }

    private void promote(String username, com.competition.team.entity.enums.UserRole role) {
        com.competition.team.entity.User user = userRepository.findByUsername(username);
        if (user != null && user.getRole() != role) {
            userRepository.updateRole(user.getId(), role);
        }
    }

    private void createIfAbsent(String username, String password, String realName,
                                String studentNo, String college, Integer grade) {
        if (userRepository.findByUsername(username) == null) {
            RegisterRequest request = new RegisterRequest(
                    username, password, realName, studentNo, college, grade,
                    username + "@example.com", null);
            userService.register(request);
        }
    }
}
