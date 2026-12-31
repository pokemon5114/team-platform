package com.competition.team.repository;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 私聊联系人查询:团队负责人与团队成员的扁平通讯录。
 */
@Mapper
public interface DirectContactRepository {

    /**
     * 可私聊的团队参与者(负责人 + 成员),去重后返回。
     *
     * @param teamIds 限定团队范围,为空表示不限(教师/管理员可看到全部)
     */
    @Select("""
            <script>
            SELECT u.id AS userId, u.real_name AS realName, u.role AS role, u.college AS college,
                   t.id AS teamId, t.name AS teamName,
                   CASE WHEN t.leader_id = u.id THEN 'LEADER' ELSE 'MEMBER' END AS memberRole
            FROM team_member tm
            JOIN team t ON t.id = tm.team_id
            JOIN `user` u ON u.id = tm.user_id
            WHERE t.status != 'CLOSED'
            <if test='teamIds != null and teamIds.size() > 0'>
              AND t.id IN
              <foreach collection='teamIds' item='tid' open='(' separator=',' close=')'>#{tid}</foreach>
            </if>
            <if test='keyword != null and keyword != ""'>
              AND (u.real_name LIKE CONCAT('%', #{keyword}, '%') OR t.name LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            ORDER BY t.id, memberRole DESC, u.id
            </script>
            """)
    List<Contact> findParticipants(@Param("teamIds") List<Long> teamIds, @Param("keyword") String keyword);

    /**
     * 管理员通讯录:平台内全部账号(学生、负责人、教师、管理员)。
     *
     * <p>管理员需要能联系任意账号,不受团队是否解散、成员是否在队的影响。
     */
    @Select("""
            <script>
            SELECT u.id AS userId, u.real_name AS realName, u.role AS role, u.college AS college,
                   NULL AS teamId, NULL AS teamName, u.role AS memberRole
            FROM `user` u
            WHERE 1 = 1
            <if test='keyword != null and keyword != ""'>
              AND (u.real_name LIKE CONCAT('%', #{keyword}, '%')
                   OR u.username LIKE CONCAT('%', #{keyword}, '%')
                   OR u.college LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            ORDER BY FIELD(u.role, 'ADMIN', 'TEACHER', 'LEADER', 'STUDENT'), u.id
            </script>
            """)
    List<Contact> findAllAccounts(@Param("keyword") String keyword);

        /**
     * 指导我所在团队的教师。
     *
     * <p>教师不在 team_member 里,单靠参与者查询学生看不到自己的指导老师,
     * 这里补一条,让学生也能主动联系指导教师。
     */
    @Select("""
            <script>
            SELECT u.id AS userId, u.real_name AS realName, u.role AS role, u.college AS college,
                   t.id AS teamId, t.name AS teamName, 'TEACHER' AS memberRole
            FROM team t
            JOIN `user` u ON u.id = t.teacher_id
            WHERE t.teacher_id IS NOT NULL
            <if test='teamIds != null and teamIds.size() > 0'>
              AND t.id IN
              <foreach collection='teamIds' item='tid' open='(' separator=',' close=')'>#{tid}</foreach>
            </if>
            <if test='keyword != null and keyword != ""'>
              AND (u.real_name LIKE CONCAT('%', #{keyword}, '%') OR t.name LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            ORDER BY t.id
            </script>
            """)
    List<Contact> findGuidingTeachers(@Param("teamIds") List<Long> teamIds, @Param("keyword") String keyword);

    /** 我参与过的团队 id */
    @Select("""
            SELECT id FROM team
            WHERE leader_id = #{userId}
               OR id IN (SELECT team_id FROM team_member WHERE user_id = #{userId})
            """)
    List<Long> findMyTeamIds(Long userId);

    /** 某位教师正在指导的团队 id */
    @Select("SELECT id FROM team WHERE teacher_id = #{teacherId}")
    List<Long> findGuidedTeamIds(Long teacherId);

    /** 某用户是否是任何团队的负责人 */
    @Select("SELECT COUNT(*) FROM team WHERE leader_id = #{userId}")
    long countLedTeams(@Param("userId") Long userId);

    /** 某用户加入的团队数 */
    @Select("SELECT COUNT(*) FROM team_member WHERE user_id = #{userId}")
    long countMemberships(@Param("userId") Long userId);

    /**
     * 团队参与者扁平视图。
     */
    class Contact {
        private Long userId;
        private String realName;
        private String role;
        private String college;
        private Long teamId;
        private String teamName;
        private String memberRole;

        public Long getUserId() {
            return userId;
        }

        public void setUserId(Long userId) {
            this.userId = userId;
        }

        public String getRealName() {
            return realName;
        }

        public void setRealName(String realName) {
            this.realName = realName;
        }

        public String getRole() {
            return role;
        }

        public void setRole(String role) {
            this.role = role;
        }

        public String getCollege() {
            return college;
        }

        public void setCollege(String college) {
            this.college = college;
        }

        public Long getTeamId() {
            return teamId;
        }

        public void setTeamId(Long teamId) {
            this.teamId = teamId;
        }

        public String getTeamName() {
            return teamName;
        }

        public void setTeamName(String teamName) {
            this.teamName = teamName;
        }

        public String getMemberRole() {
            return memberRole;
        }

        public void setMemberRole(String memberRole) {
            this.memberRole = memberRole;
        }
    }
}
