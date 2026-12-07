package com.competition.team.matching;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TagMatcherTest {

    @Test
    void matchedTags_忽略大小写与首尾空格() {
        List<String> required = List.of("Vue.js", "CSS", "JavaScript");
        Set<String> userTags = Set.of("vue.JS", " javascript ", "Java");
        List<String> matched = TagMatcher.matchedTags(required, userTags);
        assertEquals(List.of("Vue.js", "JavaScript"), matched);
    }

    @Test
    void matchRatio_无要求时为满分() {
        assertEquals(1.0, TagMatcher.matchRatio(List.of(), Set.of("Java")));
    }

    @Test
    void matchRatio_按命中比例计算() {
        List<String> required = List.of("Vue.js", "CSS", "JavaScript", "TypeScript");
        Set<String> userTags = Set.of("Vue.js", "TypeScript");
        assertEquals(0.5, TagMatcher.matchRatio(required, userTags));
    }

    @Test
    void matchingEngine_总分不超过100且构成合理() {
        MatchingEngine engine = new MatchingEngine();
        List<String> required = List.of("Java", "Spring Boot");
        Set<String> userTags = Set.of("Java", "Spring Boot", "MySQL");

        double full = engine.score(required, userTags, true, 20, true).total();
        assertEquals(100.0, full);

        double none = engine.score(required, Set.of(), false, 0, false).total();
        assertEquals(0.0, none);

        double partial = engine.score(required, Set.of("Java"), true, 10, false).total();
        assertEquals(25 + 20 + 7.5, partial);
    }
}
