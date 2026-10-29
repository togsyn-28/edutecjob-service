package com.togsyn.tech.repo;

import com.togsyn.tech.entity.Quiz;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuizRepository extends JpaRepository<Quiz, Long> {
    // Shared/seeded quizzes only (ownerUserDetails is null) -- a private,
    // paid AI-generated quiz must never show up in another user's list.
    // Also excludes anything not READY, so a still-generating or failed
    // quiz can't be started by mistake even if it were shared (belt and
    // braces -- shared quizzes are always READY in practice today).
    List<Quiz> findByOwnerUserDetailsIsNullAndGenerationStatus(String generationStatus);

    // A caller's own generated quizzes, in every generation status -- the
    // list page needs to show GENERATING/FAILED ones too, not just READY,
    // so a paid generation never silently vanishes from view.
    List<Quiz> findByOwnerUserDetails_IdOrderByIdDesc(Long userDetailsId);
}
