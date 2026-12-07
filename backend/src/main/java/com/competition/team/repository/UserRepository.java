package com.competition.team.repository;

import com.competition.team.entity.User;
import com.competition.team.entity.enums.UserRole;
import org.apache.ibatis.annotations.*;

@Mapper
public interface UserRepository {

    @Select("SELECT * FROM `user` WHERE username = #{username}")
    User findByUsername(String username);

    @Select("SELECT * FROM `user` WHERE student_no = #{studentNo}")
    User findByStudentNo(String studentNo);

    @Select("SELECT * FROM `user` WHERE email = #{email}")
    User findByEmail(String email);

    @Select("SELECT * FROM `user` WHERE id = #{id}")
    User findById(Long id);

    @Insert("INSERT INTO `user` (username, password, real_name, student_no, college, grade, role, email, phone) " +
            "VALUES (#{username}, #{password}, #{realName}, #{studentNo}, #{college}, #{grade}, #{role}, #{email}, #{phone})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(User user);

    @Update("UPDATE `user` SET real_name = #{realName}, college = #{college}, grade = #{grade}, " +
            "email = #{email}, phone = #{phone}, update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int update(User user);

    @Update("UPDATE `user` SET role = #{role} WHERE id = #{id}")
    int updateRole(@Param("id") Long id, @Param("role") UserRole role);

    @Select("SELECT COUNT(*) FROM `user`")
    long count();

    @Select("SELECT COUNT(*) FROM `user` WHERE role = #{role}")
    long countByRole(UserRole role);

    /** 负责人招募候选人:学生/负责人、未加入任何有效团队、非负责人本人 */
    @Select("""
            SELECT * FROM `user` u
            WHERE u.role IN ('STUDENT', 'LEADER')
              AND u.id <> #{leaderId}
              AND u.id NOT IN (
                  SELECT tm.user_id FROM team_member tm
                  JOIN team t ON t.id = tm.team_id
                  WHERE t.status <> 'CLOSED'
              )
            ORDER BY u.id
            """)
    java.util.List<User> findCandidatesForTeam(@Param("teamId") Long teamId, @Param("leaderId") Long leaderId);

    /** 教师列表(供团队绑定指导教师) */
    @Select("SELECT * FROM `user` WHERE role = 'TEACHER' ORDER BY id")
    java.util.List<User> findAllTeachers();
}
