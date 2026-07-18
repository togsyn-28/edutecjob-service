package com.togsyn.tech.repo;

import com.togsyn.tech.entity.TeacherProfileSkill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TeacherProfileSkillRepository extends JpaRepository<TeacherProfileSkill, Long> {

    List<TeacherProfileSkill> findByTeacherProfile_Id(Long teacherProfileId);

    void deleteByTeacherProfileId(Long teacherProfileId);
}
