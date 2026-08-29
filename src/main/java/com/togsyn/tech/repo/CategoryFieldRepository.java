package com.togsyn.tech.repo;

import com.togsyn.tech.entity.CategoryField;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoryFieldRepository extends JpaRepository<CategoryField, Long> {

    List<CategoryField> findBySkillId(Long skillId);

    List<CategoryField> findBySkillIdAndRecruiterVisibleTrue(Long skillId);
}
