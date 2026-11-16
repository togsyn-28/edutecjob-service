package com.togsyn.tech.repo;

import com.togsyn.tech.entity.QuestionExposure;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface QuestionExposureRepository extends JpaRepository<QuestionExposure, Long> {
    // Scoped to exactly one student's own exposure history -- every caller of
    // this repository MUST pass the CALLER'S OWN resolved userDetailsId (never
    // a client-supplied target ID), the same cross-student-isolation discipline
    // already used throughout this codebase (e.g. UnauthorizedAccessException
    // checks elsewhere in QuizService). This is the only lookup
    // GdExposureHistoryProvider needs; the handful of distinct metrics it
    // computes (everSeen, everSeenSemanticGroups, previousAttempt) are all
    // derived from this one result set in Java -- see that class's own
    // Javadoc for why, and for the scaling note once this exam's content
    // volume is much larger than GD's current ~109 questions.
    List<QuestionExposure> findByUserDetailsIdAndExamCategory(Long userDetailsId, String examCategory);
}
