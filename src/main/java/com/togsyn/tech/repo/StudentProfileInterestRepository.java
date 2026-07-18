package com.togsyn.tech.repo;

import com.togsyn.tech.entity.StudentProfileInterest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentProfileInterestRepository extends JpaRepository<StudentProfileInterest, Long> {

    List<StudentProfileInterest> findByStudentProfile_Id(Long studentProfileId);

    void deleteByStudentProfileId(Long studentProfileId);
}
