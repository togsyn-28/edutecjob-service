package com.togsyn.tech.repo;

import com.togsyn.tech.entity.SkillGroupMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SkillGroupMemberRepository extends JpaRepository<SkillGroupMember, Long> {

    List<SkillGroupMember> findByGroupSubskillId(Long groupSubskillId);
}
