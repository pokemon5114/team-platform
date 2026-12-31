package com.competition.team.matching;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 熟练度加权与可配置权重的单元测试
 *
 * <p>报告要求:命中标签按用户熟练度加权;匹配度权重来自配置而非硬编码。
 */
class ProficiencyWeightTest {

    @Test
    void 熟练度为3时加权结果与原算法一致() {
        List<String> required = List.of("Java", "Spring Boot");
        Set<String> tags = Set.of("Java", "Spring Boot");
        // 熟练度 3 是默认档位,权重为 1.0,历史评分不应被改变
        double ratio = TagMatcher.weightedMatchRatio(required, tags, Map.of("Java", 3, "Spring Boot", 3));
        assertEquals(1.0, ratio, 1e-9);
    }

    @Test
    void 熟练度越高命中权重越大() {
        List<String> required = List.of("Java", "Spring Boot");
        Set<String> tags = Set.of("Java", "Spring Boot");
        double low = TagMatcher.weightedMatchRatio(required, tags, Map.of("Java", 1, "Spring Boot", 1));
        double mid = TagMatcher.weightedMatchRatio(required, tags, Map.of("Java", 3, "Spring Boot", 3));
        assertTrue(low < mid, "低熟练度加权应低于默认档位");
        // 达到「一般熟练」即视为满足岗位要求,命中比例封顶为满分
        assertEquals(1.0, mid, 1e-9);
        assertEquals(1.0, TagMatcher.weightedMatchRatio(required, tags,
                Map.of("Java", 5, "Spring Boot", 5)), 1e-9);
    }

    @Test
    void 单项熟练度折算权重符合预期() {
        // 以「一般熟练(3 级)」为基准 1.0,每级相差 1/6
        assertEquals(1.0, TagMatcher.proficiencyWeight(3), 1e-9);
        assertEquals(1.0 + 1.0 / 6.0, TagMatcher.proficiencyWeight(4), 1e-9);
        assertEquals(1.0 - 1.0 / 6.0, TagMatcher.proficiencyWeight(2), 1e-9);
        // 越界值应被夹紧
        assertEquals(TagMatcher.proficiencyWeight(5), TagMatcher.proficiencyWeight(9), 1e-9);
        assertEquals(TagMatcher.proficiencyWeight(1), TagMatcher.proficiencyWeight(0), 1e-9);
    }

    @Test
    void 未命中的标签不参与加权() {
        List<String> required = List.of("Java", "Spring Boot");
        Set<String> tags = Set.of("Java");
        // 只命中一半:Spring Boot 完全没有,贡献为 0
        double ratio = TagMatcher.weightedMatchRatio(required, tags, Map.of("Java", 3));
        assertEquals(0.5, ratio, 1e-9);
        // 命中项熟练度提高后,比例随之提高,但不会超过 1
        double higher = TagMatcher.weightedMatchRatio(required, tags, Map.of("Java", 5));
        assertTrue(higher > ratio);
        assertTrue(higher <= 1.0);
    }

    @Test
    void 权重可配置且影响总分() {
        MatchingEngine engine = new MatchingEngine();
        List<String> required = List.of("Java", "Spring Boot");
        Set<String> tags = Set.of("Java", "Spring Boot");

        // 技能权重调高后,技能维度得分应随之提高
        MatchingWeights skillHeavy = new MatchingWeights(80, 10, 5, 5);
        MatchingWeights skillLight = new MatchingWeights(20, 40, 20, 20);
        double heavy = engine.score(required, tags, Map.of(), true, 20, true, skillHeavy).skill();
        double light = engine.score(required, tags, Map.of(), true, 20, true, skillLight).skill();
        assertTrue(heavy > light, "技能权重提高后技能维度得分应上升");
    }

    @Test
    void 默认权重与报告一致() {
        MatchingWeights defaults = MatchingWeights.defaults();
        assertEquals(50, defaults.skill());
        assertEquals(20, defaults.direction());
        assertEquals(15, defaults.hours());
        assertEquals(15, defaults.competitionType());
        assertEquals(100, defaults.skill() + defaults.direction() + defaults.hours() + defaults.competitionType());
    }
}
