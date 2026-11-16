package com.togsyn.tech.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Real-content, real-shuffle, real-AI-review, full student-lifecycle acceptance
 * for GD Form 1 -- the specific thing Codex's own handoff report says was
 * intentionally left undone ("Real-content positive student execution was
 * intentionally blocked; synthetic HTTP acceptance is not a substitute").
 * This exercises the ACTUAL v5 Form 1 question text/options/explanations
 * through start -> answer -> submit -> result -> history, bound by the
 * genuine (not fabricated) AI-assisted review record. No production
 * database, no HTTP layer, no activation -- in-memory repos, same pattern
 * as GdStudentEngineTest, but real content instead of GdTestFixture's
 * synthetic bank.
 */
class GdV5RealContentStudentAcceptanceTest {
    static final Path CURRICULUM_ROOT = Path.of("/Users/apple/Documents/frontend/edutecjob-ui/curriculum/competitive-academy");
    static final Path REVIEW_PATH = Path.of("/Users/apple/Documents/frontend/edutecjob-ui/docs/competitive-academy/gd-practice-release/ai-content-review");

    GdQuestionBankService source;
    QuizService engine;
    QuizRepository quizzes; QuestionRepository questions; AttemptRepository attempts; AttemptAnswerRepository answers; UserDetailsRepository users;
    Map<Long, Quiz> quizRows; Map<Long, List<Question>> questionRows; Map<Long, Attempt> attemptRows; Map<String, AttemptAnswer> answerRows;
    UserDetails student; AtomicLong next;
    String form1Id;

    @BeforeEach
    void setup() throws Exception {
        Path successor = latestSuccessor();
        source = new GdQuestionBankService();
        String bankSha = sha256(successor.resolve("question-bank.private.json"));
        String formsSha = sha256(successor.resolve("mock-definitions.private.json"));
        String reviewSha = sha256(REVIEW_PATH.resolve("ai-practice-content-review.private.json"));
        for (var e : Map.of(
                "root", successor.toString(), "bankSha", bankSha, "formsSha", formsSha, "policySha", "",
                "profiles", "test", "address", "127.0.0.1",
                "aiReviewRoot", REVIEW_PATH.toString(), "aiReviewSha", reviewSha,
                "approvedSuccessorHashesCsv", bankSha + ":" + formsSha
        ).entrySet()) ReflectionTestUtils.setField(source, e.getKey(), e.getValue());
        ReflectionTestUtils.setField(source, "enabled", false);
        ReflectionTestUtils.setField(source, "practiceEnabled", true);
        ReflectionTestUtils.setField(source, "practiceReviewMode", GdQuestionBankService.AI_ASSISTED);
        ReflectionTestUtils.setField(source, "practiceHistoryEnabled", true);
        form1Id = form1PlanId(successor.resolve("mock-definitions.private.json"));

        quizzes = mock(QuizRepository.class); questions = mock(QuestionRepository.class);
        attempts = mock(AttemptRepository.class); answers = mock(AttemptAnswerRepository.class); users = mock(UserDetailsRepository.class);
        engine = new QuizService(quizzes, questions, attempts, answers, users, mock(CertificateService.class));
        ReflectionTestUtils.setField(engine, "gdQuestionBankService", source);
        student = new UserDetails(); student.setId(1L); student.setUserId("student");
        quizRows = new HashMap<>(); questionRows = new HashMap<>(); attemptRows = new HashMap<>(); answerRows = new HashMap<>();
        next = new AtomicLong(100);
        when(users.findByUserId("student")).thenReturn(student);
        when(users.isAspirantRole(anyLong())).thenReturn(true);
        when(quizzes.findById(anyLong())).thenAnswer(i -> Optional.ofNullable(quizRows.get(i.getArgument(0))));
        when(questions.findByQuiz_IdOrderByOrderIndexAsc(anyLong())).thenAnswer(i -> questionRows.getOrDefault(i.getArgument(0), List.of()));
        when(questions.findById(anyLong())).thenAnswer(i -> questionRows.values().stream().flatMap(List::stream).filter(q -> q.getId().equals(i.getArgument(0))).findFirst());
        when(attempts.save(any())).thenAnswer(i -> { Attempt a = i.getArgument(0); if (a.getId() == null) a.setId(next.incrementAndGet()); attemptRows.put(a.getId(), a); return a; });
        when(attempts.findLockedById(anyLong())).thenAnswer(i -> Optional.ofNullable(attemptRows.get(i.getArgument(0))));
        when(attempts.findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(anyLong(), anyLong(), anyString()))
                .thenAnswer(i -> attemptRows.values().stream().filter(a -> a.getQuiz().getId().equals(i.getArgument(0)) && a.getStatus().equals(i.getArgument(2))).findFirst());
        when(attempts.existsByQuiz_IdAndUserDetails_Id(anyLong(), anyLong())).thenAnswer(i -> attemptRows.values().stream().anyMatch(a -> a.getQuiz().getId().equals(i.getArgument(0))));
        when(attempts.findFirstByQuiz_IdAndUserDetails_IdOrderByStartedAtDesc(anyLong(), anyLong())).thenAnswer(i -> attemptRows.values().stream().filter(a -> a.getQuiz().getId().equals(i.getArgument(0))).findFirst());
        when(answers.findByAttempt_Id(anyLong())).thenAnswer(i -> answerRows.values().stream().filter(a -> a.getAttempt().getId().equals(i.getArgument(0))).toList());
        when(answers.findByAttempt_IdAndQuestion_Id(anyLong(), anyLong())).thenAnswer(i -> Optional.ofNullable(answerRows.get(i.getArgument(0) + ":" + i.getArgument(1))));
        when(answers.save(any())).thenAnswer(i -> { AttemptAnswer a = i.getArgument(0); answerRows.put(a.getAttempt().getId() + ":" + a.getQuestion().getId(), a); return a; });
        when(quizzes.findByOwnerUserDetails_IdOrderByIdDesc(1L)).thenAnswer(i -> new ArrayList<>(quizRows.values()));
        when(quizzes.findByOwnerUserDetailsIsNullAndGenerationStatus(anyString())).thenReturn(List.of());
    }

    /** Builds real DB-shaped entities directly from the given form's actual v5 question text/options/explanations. */
    Quiz createFromRealForm(String formId, String language, long quizId) {
        var selected = source.prepare(formId, language);
        Quiz quiz = new Quiz();
        quiz.setId(quizId); quiz.setTitle("Agniveer GD -- " + formId + " (real v5 content)"); quiz.setDurationSeconds(3600);
        quiz.setSubCategory("AGNIVEER_GD"); quiz.setCategory("COMPETITIVE_EXAM"); quiz.setOwnerUserDetails(student);
        quiz.setGenerationStatus("READY"); quiz.setGdSourceBinding(selected.binding());
        List<Question> qs = new ArrayList<>(); int order = 0;
        for (var item : selected.items()) {
            Question q = new Question();
            q.setId(quizId * 10000L + order); q.setQuiz(quiz); q.setOrderIndex(++order); q.setSection(item.section());
            q.setPrompt(item.prompt()); q.setExplanation(item.explanation()); q.setPoints(item.points()); q.setNegativeMarkingFraction(item.negativeFraction());
            List<QuestionOption> opts = new ArrayList<>(); int o = 0;
            for (var option : item.options()) {
                QuestionOption op = new QuestionOption();
                op.setId(q.getId() * 10 + o++); op.setQuestion(q); op.setText(option.text()); op.setCorrect(option.id().equals(item.correctOptionId()));
                opts.add(op);
            }
            q.setOptions(opts); qs.add(q);
        }
        quizRows.put(quiz.getId(), quiz); questionRows.put(quiz.getId(), qs);
        return quiz;
    }

    @Test
    void realForm1FullLifecycleStartAnswerSubmitScoreHistory() throws Exception {
        realFormFullLifecycle(form1Id, 1L, "Constitution of India come into force");
    }

    @Test
    void realForm9FullLifecycleStartAnswerSubmitScoreHistory() throws Exception {
        // Form 9 is the second form activated alongside Form 1 and includes the
        // corrected GD-090 -- confirms its real content clears the exact same
        // lifecycle/security bar, not just the content-review gate.
        realFormFullLifecycle("M3B-AGNIVEER_GD-09-R5", 9L, "most responsible for trapping heat");
    }

    private void realFormFullLifecycle(String formId, long quizId, String expectedPromptFragment) throws Exception {
        Quiz quiz = createFromRealForm(formId, "ENGLISH", quizId);
        var start = engine.startAttempt(quiz.getId(), "student");

        assertThat(start.getQuestions()).hasSize(50);
        assertThat(start.getExamId()).isEqualTo("AGNIVEER_GD");
        assertThat(start.getLanguage()).isEqualTo("ENGLISH");

        // Confirm this is genuinely the real content for this form (not synthetic placeholder text).
        assertThat(start.getQuestions().stream().anyMatch(q -> q.getPrompt() != null
                && q.getPrompt().contains(expectedPromptFragment))).isTrue();

        // No answer key or private binding leaks to the student-facing response.
        String raw = new ObjectMapper().findAndRegisterModules().writeValueAsString(start);
        for (String forbidden : List.of("correctOptionId", "isCorrect", "explanation", "gdSourceBinding", "gdOptionOrderSnapshot"))
            assertThat(raw).doesNotContain(forbidden);

        // Answer the first two questions with deliberately resolved correct/incorrect
        // indices (shuffle means a fixed index like 0 is not reliably either) --
        // deterministic scoring assertion below depends on this, not on which
        // physical position the shuffle happened to land the right answer at.
        var qs = questionRows.get(quiz.getId());
        int wrongIdxQ0 = qs.get(0).getOptions().stream().filter(o -> !o.isCorrect()).map(qs.get(0).getOptions()::indexOf).findFirst().orElseThrow();
        answer(start.getAttemptId(), qs.get(0), wrongIdxQ0);
        int correctIdxQ1 = qs.get(1).getOptions().stream().filter(QuestionOption::isCorrect).map(qs.get(1).getOptions()::indexOf).findFirst().orElseThrow();
        answer(start.getAttemptId(), qs.get(1), correctIdxQ1);

        var result = engine.submitAttempt(start.getAttemptId(), "student");
        assertThat(result.getAnswers()).hasSize(50);
        assertThat(result.getTotalScore()).isEqualTo(1); // exactly one correct (q2), one incorrect (q1), 48 unanswered
        assertThat(result.getAnswers()).allMatch(a -> a.getExplanation() != null && !a.getExplanation().isBlank());

        // History and idempotent result retrieval.
        assertThat(engine.getAttemptResult(start.getAttemptId(), "student")).isEqualTo(result);
        assertThat(engine.listQuizzes("student")).anyMatch(q -> q.getId().equals(quiz.getId()) && q.getCompletedAttemptId().equals(start.getAttemptId()));

        // Cross-user isolation still holds against real content.
        assertThatThrownBy(() -> engine.getAttemptResult(start.getAttemptId(), "another-student"))
                .isInstanceOf(com.togsyn.tech.exception.UnauthorizedAccessException.class);
    }

    @Test
    void realForm1OptionsAreShuffledPerAttemptNotStoredBankOrder() {
        Quiz quiz = createFromRealForm(form1Id, "ENGLISH", 1L);
        var canonicalOrder = questionRows.get(quiz.getId()).stream().map(q -> q.getOptions().stream().map(QuestionOption::getId).toList()).toList();

        var attemptA = engine.startAttempt(quiz.getId(), "student");
        var orderA = order(attemptA);
        engine.submitAttempt(attemptA.getAttemptId(), "student");
        attemptRows.clear(); answerRows.clear();

        var attemptB = engine.startAttempt(quiz.getId(), "student");
        var orderB = order(attemptB);

        // Two independent attempts of the same real form should not both land on
        // the stored canonical order for all 50 questions simultaneously -- that
        // would be the exact A=86/109-skew exploit this whole effort targets.
        assertThat(orderA).isNotEqualTo(canonicalOrder);
        assertThat(orderB).isNotEqualTo(canonicalOrder);
        // Canonical bank entities themselves must never be mutated by shuffling.
        assertThat(questionRows.get(quiz.getId()).stream().map(q -> q.getOptions().stream().map(QuestionOption::getId).toList()).toList())
                .isEqualTo(canonicalOrder);
    }

    @Test
    void realGd090IsNotPartOfForm1SoFormEligibilityWasUnaffectedByItsCorrection() throws Exception {
        // GD-090 is used by forms 03,05,06,07,08,09,10,15, not Form 1 -- confirms
        // Form 1's existing factual/Telugu coverage didn't need a GD-090 claim.
        Path successor = latestSuccessor();
        JsonNode forms = new ObjectMapper().readTree(Files.readAllBytes(successor.resolve("mock-definitions.private.json")));
        JsonNode form1 = null;
        for (JsonNode f : forms.path("plans")) if (f.path("planId").asText().equals(form1Id)) form1 = f;
        assertThat(form1).isNotNull();
        List<String> ids = new ArrayList<>();
        form1.path("questionIds").forEach(n -> ids.add(n.asText()));
        assertThat(ids).noneMatch(id -> id.contains("090"));
    }

    List<List<Long>> order(AttemptStartResponseDTO a) {
        return a.getQuestions().stream().map(q -> q.getOptions().stream().map(o -> o.getId()).toList()).toList();
    }

    void answer(Long attemptId, Question q, int index) {
        var dto = new SubmitAnswerRequestDTO(); dto.setQuestionId(q.getId()); dto.setSelectedOptionId(q.getOptions().get(index).getId());
        engine.submitAnswer(attemptId, "student", dto);
    }

    static String form1PlanId(Path formsPath) throws Exception {
        JsonNode forms = new ObjectMapper().readTree(Files.readAllBytes(formsPath));
        for (JsonNode plan : forms.path("plans")) if (plan.path("planId").asText().startsWith("M3B-AGNIVEER_GD-01-")) return plan.path("planId").asText();
        throw new IllegalStateException("Form 1 not found");
    }

    static Path latestSuccessor() {
        try (var dirs = Files.list(CURRICULUM_ROOT)) {
            return dirs.filter(p -> p.getFileName().toString().matches("gd-successor-v\\d+"))
                    .max(Comparator.comparingInt(p -> Integer.parseInt(p.getFileName().toString().replaceAll("\\D", ""))))
                    .orElseThrow();
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    static String sha256(Path p) throws Exception {
        return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p)));
    }
}
