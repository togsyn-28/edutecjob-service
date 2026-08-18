package com.togsyn.tech.repo;

import com.togsyn.tech.entity.StudentProfileInterest;
import com.togsyn.tech.entity.UserDetails;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StudentProfileInterestRepository extends JpaRepository<StudentProfileInterest, Long> {

    List<StudentProfileInterest> findByStudentProfile_Id(Long studentProfileId);

    void deleteByStudentProfileId(Long studentProfileId);
    @Query("SELECT DISTINCT spi.studentProfile.userDetails FROM StudentProfileInterest spi " +
            "WHERE spi.subSkill.id IN :subSkillIds")
    List<UserDetails> findDistinctUsersBySubSkillIdIn(@Param("subSkillIds") List<Long> subSkillIds);

    @Query("SELECT spi.subSkill.id FROM StudentProfileInterest spi " +
            "WHERE spi.studentProfile.userDetails.userId = :userId")
    List<Long> findSubSkillIdsByUserId(@Param("userId") String userId);
}
