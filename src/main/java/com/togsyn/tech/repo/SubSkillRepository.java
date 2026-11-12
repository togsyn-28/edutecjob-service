package com.togsyn.tech.repo;

import com.togsyn.tech.entity.SubSkill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubSkillRepository extends JpaRepository<SubSkill, Long> {

    List<SubSkill> findBySkillId(Long skillId);

    Optional<SubSkill> findByNameIgnoreCase(String name);

    Optional<SubSkill> findBySkillIdAndNameIgnoreCase(Long skillId, String name);
}
