package com.togsyn.tech.repo;

import com.togsyn.tech.entity.Attempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from Attempt a where a.id = :id")
    Optional<Attempt> findLockedById(@org.springframework.data.repository.query.Param("id") Long id);

    List<Attempt> findByUserDetails_IdOrderByStartedAtDesc(Long userDetailsId);

    // "First...OrderByStartedAtDesc" defensively picks the most recent if
    // more than one IN_PROGRESS row somehow exists for the same quiz+user.
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<Attempt> findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(Long quizId, Long userDetailsId, String status);

    boolean existsByQuiz_IdAndUserDetails_Id(Long quizId, Long userDetailsId);

    // Latest attempt regardless of status -- used to show a completed
    // (SUBMITTED/EXPIRED) attempt's score on the list page, not just
    // whether one is currently resumable.
    Optional<Attempt> findFirstByQuiz_IdAndUserDetails_IdOrderByStartedAtDesc(Long quizId, Long userDetailsId);
}
