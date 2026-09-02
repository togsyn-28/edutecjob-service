package com.togsyn.tech.repo;

import com.togsyn.tech.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, Long> {

    Optional<Company> findByCompanyNameIgnoreCase(String companyName);

    // Companies scoped to the given category, plus the universal ones
    // (skill_id IS NULL — currently just the "Other" row).
    List<Company> findBySkillIdOrSkillIdIsNull(Long skillId);

}
