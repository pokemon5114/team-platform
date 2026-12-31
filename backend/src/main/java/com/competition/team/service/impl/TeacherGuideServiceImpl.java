package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.JsonUtils;
import com.competition.team.dto.response.RecruitmentView;
import com.competition.team.dto.response.TeacherGuideView;
import com.competition.team.dto.response.TeamView;
import com.competition.team.entity.Team;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.UserRole;
import com.competition.team.repository.InvitationRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.repository.UserSkillTagRepository;
import com.competition.team.service.interfaces.TeacherGuideService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 指导教师发现服务实现。
 *
 * <p>「方向契合度」的算法与平台匹配算法保持同一套思路:
 * 把教师的研究方向抽象成一组技能标签,再与团队岗位需求做重合度计算。
 *
 * <p>教师的方向由两部分构成:
 * <ul>
 *   <li>教师本人声明的技能标签(个人主页的技能标签与熟练度)</li>
 *   <li>教师已指导团队发布的岗位技能要求(实际带过什么方向)</li>
 * </ul>
 * 两者合并后与本团队需求做匹配,命中标签越多、契合度越高。
 */
@Service
@RequiredArgsConstructor
public class TeacherGuideServiceImpl implements TeacherGuideService {

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final RecruitmentRepository recruitmentRepository;
    private final UserSkillTagRepository userSkillTagRepository;
    private final InvitationRepository invitationRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TeacherGuideView> recommend(Long userId, Long teamId, String keyword) {
        Team team = teamRepository.findById(teamId);
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (!team.getLeaderId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队负责人可查看指导教师推荐");
        }
        Set<String> needs = teamNeeds(teamId);
        List<TeacherGuideView> result = new ArrayList<>();
        for (User teacher : userRepository.findAllTeachers()) {
            if (keyword != null && !keyword.isBlank()) {
                String key = keyword.trim().toLowerCase(Locale.ROOT);
                boolean hit = containsIgnoreCase(teacher.getRealName(), key)
                        || containsIgnoreCase(teacher.getCollege(), key);
                if (!hit) {
                    continue;
                }
            }
            result.add(buildView(teacher, team, needs));
        }
        // 按契合度降序,同分时指导团队少的优先(给新老师机会)
        result.sort(Comparator
                .comparingInt(TeacherGuideView::getDirectionScore).reversed()
                .thenComparingInt(v -> v.getGuidedTeamCount() == null ? 0 : v.getGuidedTeamCount()));
        return result;
    }

    /** 组装单个教师的推荐视图 */
    private TeacherGuideView buildView(User teacher, Team team, Set<String> needs) {
        TeacherGuideView view = new TeacherGuideView();
        view.setTeacherId(teacher.getId());
        view.setRealName(teacher.getRealName());
        view.setCollege(teacher.getCollege());
        view.setEmail(teacher.getEmail());
        view.setPhone(teacher.getPhone());
        view.setBound(team.getTeacherId() != null && team.getTeacherId().equals(teacher.getId()));

        List<TeamView> guidedTeams = teamRepository.findByTeacherId(teacher.getId());
        view.setGuidedTeamCount(guidedTeams.size());
        List<String> names = new ArrayList<>();
        for (TeamView guided : guidedTeams) {
            if (names.size() >= 3) {
                break;
            }
            names.add(guided.getName());
        }
        view.setGuidedTeamNames(names);

        // 方向标签:本人技能标签 + 已指导团队的岗位需求
        Set<String> direction = new LinkedHashSet<>();
        userSkillTagRepository.findTagsByUserId(teacher.getId())
                .forEach(tag -> direction.add(tag.getTagName()));
        for (TeamView guided : guidedTeams) {
            for (String need : teamNeeds(guided.getId())) {
                direction.add(need);
            }
        }
        Set<String> lowerDirection = new LinkedHashSet<>();
        for (String tag : direction) {
            lowerDirection.add(tag.trim().toLowerCase(Locale.ROOT));
        }
        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String need : needs) {
            if (lowerDirection.contains(need.trim().toLowerCase(Locale.ROOT))) {
                matched.add(need);
            } else {
                missing.add(need);
            }
        }
        view.setMatchedTags(matched);
        view.setMissingTags(missing);
        view.setDirectionScore(directionScore(needs.size(), matched.size()));

        boolean invited = invitationRepository.findPendingByTeamAndUser(team.getId(), teacher.getId()) != null;
        view.setInvited(invited);
        view.setAvailable(!view.getBound() && !invited);
        view.setReason(reasonOf(view, needs));
        return view;
    }

    /** 团队发布的岗位所需的技能标签 */
    private Set<String> teamNeeds(Long teamId) {
        Set<String> needs = new LinkedHashSet<>();
        for (RecruitmentView view : recruitmentRepository.findByTeamId(teamId)) {
            needs.addAll(JsonUtils.parseList(view.getSkillRequirements()));
        }
        return needs;
    }

    /**
     * 方向契合度:命中标签占比为基准,再按命中数量给予少量加成,
     * 避免「只命中一个标签」与「命中很多标签」得分过于接近。
     */
    private int directionScore(int needCount, int matchedCount) {
        if (needCount <= 0) {
            // 团队还没发布岗位时,以教师指导过的团队数量给出基础分
            return 60;
        }
        double ratio = (double) matchedCount / needCount;
        double bonus = Math.min(0.15, matchedCount * 0.05);
        return (int) Math.round(Math.min(1.0, ratio + bonus) * 100);
    }

    /** 匹配理由文案 */
    private String reasonOf(TeacherGuideView view, Set<String> needs) {
        StringBuilder sb = new StringBuilder();
        if (needs.isEmpty()) {
            sb.append("本团队尚未发布岗位,可参考该老师已指导的团队");
        } else if (!view.getMatchedTags().isEmpty()) {
            sb.append("研究方向覆盖本团队所需:").append(String.join("、", view.getMatchedTags()));
            if (!view.getMissingTags().isEmpty()) {
                sb.append(";暂未覆盖:").append(String.join("、", view.getMissingTags()));
            }
        } else {
            sb.append("暂无与本团队需求重合的方向标签");
        }
        if (view.getGuidedTeamCount() != null && view.getGuidedTeamCount() > 0) {
            sb.append(";已指导 ").append(view.getGuidedTeamCount()).append(" 个团队");
        }
        return sb.toString();
    }

    private boolean containsIgnoreCase(String value, String keyword) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(keyword);
    }
}
