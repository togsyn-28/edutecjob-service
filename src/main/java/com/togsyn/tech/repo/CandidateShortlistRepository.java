package com.togsyn.tech.repo;

import com.togsyn.tech.entity.CandidateShortlist;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CandidateShortlistRepository
        extends JpaRepository<CandidateShortlist, Long> {

    boolean existsByRecruiterUserIdAndCandidateUserId(
            String recruiterUserId,
            String candidateUserId);

    long countByRecruiterUserId(String recruiterUserId);

    List<CandidateShortlist> findByRecruiterUserId(
            String recruiterUserId);

    void deleteByRecruiterUserIdAndCandidateUserId(
            String recruiterUserId,
            String candidateUserId
    );

}
