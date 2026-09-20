package com.togsyn.tech.controller;

import com.togsyn.tech.dto.AttemptResultDTO;
import com.togsyn.tech.dto.AttemptStartResponseDTO;
import com.togsyn.tech.dto.QuizSummaryDTO;
import com.togsyn.tech.dto.SubmitAnswerRequestDTO;
import com.togsyn.tech.service.QuizService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/quizzes")
@RequiredArgsConstructor
public class QuizController {

    private final QuizService quizService;

    @GetMapping
    public ResponseEntity<List<QuizSummaryDTO>> listQuizzes() {
        return ResponseEntity.ok(quizService.listQuizzes());
    }

    @PostMapping("/{quizId}/attempts")
    public ResponseEntity<AttemptStartResponseDTO> startAttempt(
            @PathVariable Long quizId,
            @AuthenticationPrincipal Jwt jwt) {
        String callerUserId = jwt.getSubject();
        return ResponseEntity.ok(quizService.startAttempt(quizId, callerUserId));
    }

    @PostMapping("/attempts/{attemptId}/answers")
    public ResponseEntity<Void> submitAnswer(
            @PathVariable Long attemptId,
            @RequestBody SubmitAnswerRequestDTO request,
            @AuthenticationPrincipal Jwt jwt) {
        String callerUserId = jwt.getSubject();
        quizService.submitAnswer(attemptId, callerUserId, request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/attempts/{attemptId}/submit")
    public ResponseEntity<AttemptResultDTO> submitAttempt(
            @PathVariable Long attemptId,
            @AuthenticationPrincipal Jwt jwt) {
        String callerUserId = jwt.getSubject();
        return ResponseEntity.ok(quizService.submitAttempt(attemptId, callerUserId));
    }

    @GetMapping("/attempts/{attemptId}/result")
    public ResponseEntity<AttemptResultDTO> getAttemptResult(
            @PathVariable Long attemptId,
            @AuthenticationPrincipal Jwt jwt) {
        String callerUserId = jwt.getSubject();
        return ResponseEntity.ok(quizService.getAttemptResult(attemptId, callerUserId));
    }

}
