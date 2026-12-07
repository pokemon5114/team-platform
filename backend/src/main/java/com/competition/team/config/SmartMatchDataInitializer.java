package com.competition.team.config;

import com.competition.team.dto.response.RecruitmentView;
import com.competition.team.entity.MatchPreference;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.RecruitmentStatus;
import com.competition.team.repository.MatchPreferenceRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 双向志愿演示数据:为演示学生填报志愿,让「稳定匹配」开箱可见结果。
 * 幂等:已有任何志愿记录则跳过。
 */
@Slf4j
@Component
@Order(3)
@RequiredArgsConstructor
public class SmartMatchDataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final RecruitmentRepository recruitmentRepository;
    private final MatchPreferenceRepository matchPreferenceRepository;

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (matchPreferenceRepository.count() > 0) {
                return;
            }
            List<RecruitmentView> open = recruitmentRepository.page(
                    null, RecruitmentStatus.OPEN, false, 0, 100);
            if (open.isEmpty()) {
                return;
            }
            User lisi = userRepository.findByUsername("student002");
            User zhaoliu = userRepository.findByUsername("student004");
            if (lisi != null) {
                List<Long> choices = new ArrayList<>();
                addIfPresent(choices, open, "数学建模美赛集训队", "建模手/写作手");
                save(lisi.getId(), choices);
            }
            if (zhaoliu != null) {
                List<Long> choices = new ArrayList<>();
                addIfPresent(choices, open, "智创未来·AI二手交易平台", "算法工程师");
                addIfPresent(choices, open, "数学建模美赛集训队", "建模手/写作手");
                save(zhaoliu.getId(), choices);
            }
            log.info("双向志愿演示数据初始化完成");
        } catch (Exception e) {
            log.warn("双向志愿演示数据初始化失败(不影响系统使用): {}", e.getMessage());
        }
    }

    private void addIfPresent(List<Long> choices, List<RecruitmentView> open,
                              String teamName, String positionName) {
        open.stream()
                .filter(view -> positionName.equals(view.getPositionName())
                        && (teamName == null || teamName.equals(view.getTeamName())))
                .findFirst()
                .ifPresent(view -> choices.add(view.getId()));
    }

    private void save(Long userId, List<Long> recruitmentIds) {
        if (recruitmentIds.isEmpty()) {
            return;
        }
        for (int i = 0; i < recruitmentIds.size(); i++) {
            MatchPreference preference = new MatchPreference();
            preference.setUserId(userId);
            preference.setRecruitmentId(recruitmentIds.get(i));
            preference.setRankNo(i + 1);
            matchPreferenceRepository.insert(preference);
        }
    }
}
