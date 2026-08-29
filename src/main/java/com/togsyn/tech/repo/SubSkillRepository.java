package com.togsyn.tech.repo;

import com.togsyn.tech.entity.SubSkill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubSkillRepository extends JpaRepository<SubSkill, Long> {

    List<SubSkill> findBySkillId(Long skillId);
}
