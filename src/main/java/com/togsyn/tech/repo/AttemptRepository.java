package com.togsyn.tech.repo;

import com.togsyn.tech.entity.Attempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {
    List<Attempt> findByUserDetails_IdOrderByStartedAtDesc(Long userDetailsId);
}
