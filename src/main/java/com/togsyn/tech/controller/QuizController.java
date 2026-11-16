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
    public ResponseEntity<List<QuizSummaryDTO>> listQuizzes(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(quizService.listQuizzes(jwt.getSubject()));
    }

    @PostMapping("/{quizId}/attempts")
    public ResponseEntity<AttemptStartResponseDTO> startAttempt(
            @PathVariable Long quizId,
            @AuthenticationPrincipal Jwt jwt) {
        String callerUserId = jwt.getSubject();
        return ResponseEntity.ok(quizService.startAttempt(quizId, callerUserId));
    }

    // Used when the attempt page itself is reloaded directly (network drop,
    // browser refresh) instead of navigated to from the quiz list -- reads
    // current state without creating a new attempt.
    @GetMapping("/attempts/{attemptId}")
    public ResponseEntity<AttemptStartResponseDTO> getAttemptState(
            @PathVariable Long attemptId,
            @RequestParam(required=false) String language,
            @AuthenticationPrincipal Jwt jwt) {
        String callerUserId = jwt.getSubject();
        return ResponseEntity.ok(quizService.getAttemptState(attemptId, callerUserId,language));
    }

    @PostMapping("/attempts/{attemptId}/pause")
    public ResponseEntity<AttemptStartResponseDTO> pauseAttempt(
            @PathVariable Long attemptId,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(quizService.pauseAttempt(attemptId, jwt.getSubject()));
    }

    @PostMapping("/attempts/{attemptId}/resume")
    public ResponseEntity<AttemptStartResponseDTO> resumeAttempt(
            @PathVariable Long attemptId,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(quizService.resumeAttempt(attemptId, jwt.getSubject()));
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
