package com.togsyn.tech.repo;

import com.togsyn.tech.entity.AttemptAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AttemptAnswerRepository extends JpaRepository<AttemptAnswer, Long> {
    List<AttemptAnswer> findByAttempt_Id(Long attemptId);
    Optional<AttemptAnswer> findByAttempt_IdAndQuestion_Id(Long attemptId, Long questionId);
}
