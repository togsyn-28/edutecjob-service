package com.togsyn.tech.repo;

import com.togsyn.tech.entity.UserSkill;   // ✅ Required import
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserSkillRepository extends JpaRepository<UserSkill, Long> {
    List<UserSkill> findBySkill_Id(Long skillId);
}
