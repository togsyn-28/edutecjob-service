package com.togsyn.tech.repo;

import com.togsyn.tech.entity.TeacherProfileSkill;
import com.togsyn.tech.entity.UserDetails;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TeacherProfileSkillRepository extends JpaRepository<TeacherProfileSkill, Long> {

    List<TeacherProfileSkill> findByTeacherProfile_Id(Long teacherProfileId);

    void deleteByTeacherProfileId(Long teacherProfileId);
    @Query("SELECT DISTINCT tps.teacherProfile.userDetails FROM TeacherProfileSkill tps " +
            "WHERE tps.subSkill.id IN :subSkillIds")
    List<UserDetails> findDistinctUsersBySubSkillIdIn(@Param("subSkillIds") List<Long> subSkillIds);

    @Query("SELECT tps.subSkill.id FROM TeacherProfileSkill tps " +
            "WHERE tps.teacherProfile.userDetails.userId = :userId")
    List<Long> findSubSkillIdsByUserId(@Param("userId") String userId);

}
