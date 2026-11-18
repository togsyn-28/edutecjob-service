package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

/** Phase 8 Part A -- the ASO equivalent of GdRealPostgresConcurrencyTest:
 * full attempt lifecycle (start/answer/submit/score/result/history),
 * language switching, cross-student isolation, concurrency and rollback,
 * against a REAL disposable PostgreSQL database. Uses a synthetic, fully-
 * approved fixture bank (same generator AsoDynamicAssemblyServiceTest uses
 * in ai-service) and a genuinely DYNAMIC-shaped binding -- the real v5 draft
 * bank has 0 individually-approved questions, so it cannot produce a
 * successful attempt at all; that refusal is already covered by
 * AsoApprovedQuestionPoolTest's real-content test. This test proves the
 * ENGINE works correctly once content is actually approved. */
@DataJpaTest
@Import({QuizService.class, CertificateService.class, GdQuestionBankService.class, AsoQuestionBankService.class})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DirtiesContext
class AsoRealPostgresLifecycleTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:18");

    @org.springframework.test.context.DynamicPropertySource
    static void props(org.springframework.test.context.DynamicPropertyRegistry registry) {
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @TempDir Path root;

    @Autowired QuizRepository quizzes;
    @Autowired QuestionRepository questions;
    @Autowired AttemptRepository attempts;
    @Autowired AttemptAnswerRepository attemptAnswers;
    @Autowired UserDetailsRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository userRoles;
    @Autowired QuestionExposureRepository exposures;
    @Autowired QuizService engine;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    AsoQuestionBankService source;
    UserDetails student;
    String bankVersionId;

    @BeforeEach void setup() throws Exception {
        jdbc.execute("CREATE UNIQUE INDEX IF NOT EXISTS uq_attempts_quiz_user_inprogress ON attempts (quiz_id, user_details_id) WHERE status = 'IN_PROGRESS'");
        jdbc.execute("CREATE UNIQUE INDEX IF NOT EXISTS uq_question_exposures_attempt_question ON question_exposures (attempt_id, question_id)");
        jdbc.execute("TRUNCATE question_exposures, attempt_answers, attempts, question_options, questions, quizzes, user_role, roles, user_details CASCADE");

        writeFixture(root);
        source = new AsoQuestionBankService();
        ReflectionTestUtils.setField(source, "root", root.toString());
        ReflectionTestUtils.setField(source, "bankSha", sha256(root.resolve("question-bank.private.json")));
        ReflectionTestUtils.setField(source, "blueprintSha", sha256(root.resolve("blueprint.v1.json")));
        ReflectionTestUtils.setField(source, "formsSha", sha256(root.resolve("mock-definitions.private.json")));
        bankVersionId = source.activeVersionId();
        ReflectionTestUtils.setField(engine, "asoQuestionBankService", source);
        ReflectionTestUtils.setField(engine, "asoScoredEnabled", true);

        Role aspirant = roles.save(role("role_aspirant"));
        student = users.save(newUser("aso-student-" + UUID.randomUUID()));
        UserRole link = new UserRole(); link.setUserDetails(student); link.setRole(aspirant);
        userRoles.save(link);
    }

    static String sha256(Path p) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(java.nio.file.Files.readAllBytes(p)));
    }

    static final String BANK_VERSION = "aso-lifecycle-test-fixture-v1";

    /** Self-contained synthetic fixture -- 150 individually-approved BASIC
     * questions per paper, one flat topic each (this test exercises attempt
     * lifecycle/concurrency/language-switch, not blueprint-quota correctness,
     * which AsoDynamicAssemblyServiceTest in ai-service already covers in
     * depth against the real official per-topic quotas). Deliberately not
     * shared with that class -- different Gradle module, no shared test
     * source set between ai-service and edutecjob-service. */
    static void writeFixture(Path root) throws Exception {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var bank = mapper.createObjectNode();
        bank.put("schemaVersion", "1.0.0").put("examId", "TGPSC_ASO").put("bankVersion", BANK_VERSION);
        var questionsNode = bank.putArray("questions");
        int seq = 1;
        for (String paperId : List.of("PAPER_I", "PAPER_II")) {
            for (int i = 0; i < 150; i++) {
                String id = "ASO-LC" + (seq++);
                var q = mapper.createObjectNode();
                q.put("id", id).put("paperId", paperId).put("topic", paperId.equals("PAPER_I") ? "POLITY" : "PROBABILITY")
                    .put("difficulty", "BASIC").put("status", "APPROVED")
                    .put("educatorApproved", true).put("teluguApproved", true).put("correctOptionId", "A");
                var options = q.putArray("options");
                for (String optId : List.of("A", "B", "C", "D")) {
                    var opt = mapper.createObjectNode().put("id", optId);
                    opt.putObject("text").put("en", id + " " + optId + " en").put("te", id + " " + optId + " te");
                    options.add(opt);
                }
                q.putObject("question").put("en", id + " prompt en").put("te", id + " prompt te");
                q.putObject("explanation").put("en", id + " explanation en").put("te", id + " explanation te");
                questionsNode.add(q);
            }
        }
        java.nio.file.Files.writeString(root.resolve("question-bank.private.json"), bank.toString());

        var blueprint = mapper.createObjectNode();
        blueprint.put("schemaVersion", "1.0.0").put("bankVersion", BANK_VERSION)
            .put("officialMarkingVerified", true).put("correctAnswerMarks", 1).put("wrongAnswerPenalty", 0.0);
        var papers = blueprint.putArray("papers");
        papers.add(mapper.createObjectNode().put("paperId", "PAPER_I").put("questionCount", 150).put("durationSeconds", 9000));
        papers.add(mapper.createObjectNode().put("paperId", "PAPER_II").put("questionCount", 150).put("durationSeconds", 9000));
        java.nio.file.Files.writeString(root.resolve("blueprint.v1.json"), blueprint.toString());

        java.nio.file.Files.writeString(root.resolve("mock-definitions.private.json"), "{}");
    }

    static final java.util.concurrent.atomic.AtomicLong NEXT_ROLE_ID = new java.util.concurrent.atomic.AtomicLong(1);
    Role role(String code) { Role r = new Role(); r.setRoleId(NEXT_ROLE_ID.getAndIncrement()); r.setRoleCode(code); r.setRoleName(code); return r; }
    UserDetails newUser(String userId) { UserDetails u = new UserDetails(); u.setUserId(userId); u.setActive(true); return u; }

    /** Mirrors AsoDynamicAssemblyService.encodeBinding() (ai-service) exactly. */
    String dynamicBinding(List<String> questionIds, String language) throws Exception {
        var json = new com.fasterxml.jackson.databind.ObjectMapper();
        var node = json.createObjectNode();
        node.put("mode", "DYNAMIC").put("approvedBankVersionId", bankVersionId).put("language", language);
        var ids = node.putArray("questionIds"); questionIds.forEach(ids::add);
        return json.writeValueAsString(node);
    }

    /** All 150 of the synthetic fixture's real (eligible) question IDs for ONE
     * paper, in the SAME deterministic order AsoDynamicAssemblyServiceTest's
     * own writeFixture() emits them -- exactly what a genuine dynamic
     * assembly would have decided for a brand-new attempt, just without
     * re-deriving the selection logic here. A real dynamic binding is always
     * scoped to exactly one paper -- see
     * AsoDynamicAssemblyService.assembleForNewAttempt() (ai-service), which
     * requires a single paperId -- never both papers in one binding. */
    List<String> syntheticQuestionIdsForPaper(String paperId) {
        return source.activeQuestionMetadata().stream()
            .filter(m -> paperId.equals(m.paperId()))
            .map(AsoQuestionBankService.QuestionMetadata::questionId)
            .toList();
    }

    Quiz createGenuinelyDynamicAsoQuiz(long seed, String language, String paperId) throws Exception {
        List<String> ids = syntheticQuestionIdsForPaper(paperId);
        assertThat(ids).hasSize(150);
        String binding = dynamicBinding(ids, language);

        Quiz quiz = new Quiz();
        quiz.setTitle("Real-Postgres dynamic ASO " + seed);
        quiz.setDurationSeconds(9000); quiz.setSubCategory("TGPSC_ASO"); quiz.setCategory("COMPETITIVE_EXAM");
        quiz.setOwnerUserDetails(student); quiz.setGenerationStatus("READY"); quiz.setAsoSourceBinding(binding);
        quiz.setLanguage(language); quiz.setGenerationTier("BASIC");
        quiz = quizzes.save(quiz);
        int order = 0;
        for (String id : ids) {
            var item = source.questionContent(id, language);
            Question q = new Question();
            q.setQuiz(quiz); q.setOrderIndex(++order); q.setSection(item.paperId()); q.setPrompt(item.prompt());
            q.setExplanation(item.explanation()); q.setPoints(item.correctMarks()); q.setNegativeMarkingFraction(item.negativeFraction());
            q.setSourceQuestionId(item.id());
            List<QuestionOption> opts = new ArrayList<>();
            for (var option : item.options()) {
                QuestionOption op = new QuestionOption(); op.setQuestion(q); op.setText(option.text());
                op.setCorrect(option.id().equals(item.correctOptionId())); opts.add(op);
            }
            q.setOptions(opts);
            questions.save(q);
        }
        return quiz;
    }

    @Test void startAttemptProducesPaperIFirstWithCorrectStructureAndNoAnswerKeyLeak() throws Exception {
        Quiz quiz = createGenuinelyDynamicAsoQuiz(1, "ENGLISH", "PAPER_I");
        ReflectionTestUtils.setField(engine, "questionExposureRepository", exposures);

        var start = engine.startAttempt(quiz.getId(), student.getUserId());

        assertThat(start.getExamId()).isEqualTo("TGPSC_ASO");
        assertThat(start.getActivePaperId()).isEqualTo("PAPER_I");
        assertThat(start.getQuestions()).hasSize(150).allMatch(q -> "PAPER_I".equals(q.getSection()));
        // A single-paper quiz has no second paper to transition into -- just
        // the one window covering its whole duration, not two.
        assertThat(start.getPaperWindows()).hasSize(1);

        String stateJson = new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules()
            .writeValueAsString(start);
        for (String forbidden : List.of("correctOptionId", "isCorrect", "asoSourceBinding")) assertThat(stateJson).doesNotContain(forbidden);
    }

    @Test void answeringAndSubmittingScoresCorrectlyAgainstRealPostgres() throws Exception {
        Quiz quiz = createGenuinelyDynamicAsoQuiz(2, "ENGLISH", "PAPER_I");
        ReflectionTestUtils.setField(engine, "questionExposureRepository", exposures);

        var start = engine.startAttempt(quiz.getId(), student.getUserId());
        Long attemptId = start.getAttemptId();

        Long firstQuestionId = jdbc.queryForObject(
            "SELECT id FROM questions WHERE quiz_id = ? ORDER BY order_index ASC LIMIT 1", Long.class, quiz.getId());
        Long correctOptionId = jdbc.queryForObject(
            "SELECT id FROM question_options WHERE question_id = ? AND is_correct = true LIMIT 1", Long.class, firstQuestionId);
        var answerDto = new SubmitAnswerRequestDTO();
        answerDto.setQuestionId(firstQuestionId); answerDto.setSelectedOptionId(correctOptionId);
        engine.submitAnswer(attemptId, student.getUserId(), answerDto);

        // A single-paper quiz is its own complete, standalone test -- unlike
        // the combined two-paper shape, it can be submitted immediately,
        // the same as every other exam type on this platform.
        var result = engine.submitAttempt(attemptId, student.getUserId());
        assertThat(result.getTotalScore()).isEqualTo(1); // one correct answer, 1 mark, no negative marking
        assertThat(result.getAnswers()).hasSize(150);

        assertThatThrownBy(() -> engine.getAttemptResult(attemptId, "someone-else"))
            .isInstanceOf(com.togsyn.tech.exception.UnauthorizedAccessException.class);
    }

    @Test void languageSwitchingOnAGenuinelyDynamicallyBoundAsoAttemptWorksAgainstRealPostgres() throws Exception {
        Quiz quiz = createGenuinelyDynamicAsoQuiz(3, "ENGLISH", "PAPER_I");
        ReflectionTestUtils.setField(engine, "questionExposureRepository", exposures);

        var start = engine.startAttempt(quiz.getId(), student.getUserId());
        assertThat(start.getQuestions()).hasSize(150);
        assertThat(start.getQuestions()).noneMatch(q -> q.getPrompt().endsWith(" te"));

        var switched = engine.getAttemptState(start.getAttemptId(), student.getUserId(), "TELUGU");
        assertThat(switched.getQuestions()).allMatch(q -> q.getPrompt().endsWith(" te"));

        var switchedBack = engine.getAttemptState(start.getAttemptId(), student.getUserId(), "ENGLISH");
        assertThat(switchedBack.getQuestions()).noneMatch(q -> q.getPrompt().endsWith(" te"));
    }

    @Test void exposureIsRecordedOnlyForTheDynamicPathWithTheRealBankVersionId() throws Exception {
        Quiz quiz = createGenuinelyDynamicAsoQuiz(4, "ENGLISH", "PAPER_I");
        ReflectionTestUtils.setField(engine, "questionExposureRepository", exposures);

        engine.startAttempt(quiz.getId(), student.getUserId());

        List<QuestionExposure> recorded = exposures.findByUserDetailsIdAndExamCategory(student.getId(), "TGPSC_ASO");
        assertThat(recorded).hasSize(150);
        assertThat(recorded.stream().map(QuestionExposure::getQuestionId).distinct().count()).isEqualTo(150);
        assertThat(recorded).allMatch(e -> bankVersionId.equals(e.getApprovedBankVersionId()));
    }

    @Test void twoConcurrentStartAttemptCallsForTheSameAsoQuizAndStudentProduceExactlyOneAttemptAndOneExposureSet() throws Exception {
        Quiz quiz = createGenuinelyDynamicAsoQuiz(5, "ENGLISH", "PAPER_I");
        ReflectionTestUtils.setField(engine, "questionExposureRepository", exposures);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch startLine = new CountDownLatch(1);
        Callable<AttemptStartResponseAndError> race = () -> {
            startLine.await();
            try { return new AttemptStartResponseAndError(engine.startAttempt(quiz.getId(), student.getUserId()), null); }
            catch (Exception ex) { return new AttemptStartResponseAndError(null, ex); }
        };
        Future<AttemptStartResponseAndError> f1 = pool.submit(race);
        Future<AttemptStartResponseAndError> f2 = pool.submit(race);
        startLine.countDown();
        var r1 = f1.get(30, TimeUnit.SECONDS);
        var r2 = f2.get(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(r1.error).isNull();
        assertThat(r2.error).isNull();
        assertThat(r1.response.getAttemptId()).isEqualTo(r2.response.getAttemptId());

        long attemptCount = attempts.findByUserDetails_IdOrderByStartedAtDesc(student.getId()).stream()
            .filter(a -> a.getQuiz().getId().equals(quiz.getId())).count();
        assertThat(attemptCount).isEqualTo(1);

        List<QuestionExposure> recorded = exposures.findByUserDetailsIdAndExamCategory(student.getId(), "TGPSC_ASO");
        assertThat(recorded).hasSize(150); // exactly one full set, never duplicated by the loser
    }

    @Test void tenConcurrentStartAttemptCallsAcrossDifferentAsoStudentsEachGetTheirOwnIsolatedAttemptAndExposure() throws Exception {
        Quiz sharedQuiz = createGenuinelyDynamicAsoQuiz(6, "ENGLISH", "PAPER_I");
        sharedQuiz.setOwnerUserDetails(null);
        quizzes.save(sharedQuiz);
        ReflectionTestUtils.setField(engine, "questionExposureRepository", exposures);

        int n = 10;
        List<UserDetails> many = new ArrayList<>();
        Role aspirant = roles.findByRoleCode("role_aspirant").orElseThrow();
        for (int i = 0; i < n; i++) {
            UserDetails u = users.save(newUser("concurrent-aso-student-" + i + "-" + UUID.randomUUID()));
            UserRole link = new UserRole(); link.setUserDetails(u); link.setRole(aspirant);
            userRoles.save(link);
            many.add(u);
        }

        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch startLine = new CountDownLatch(1);
        AtomicInteger failures = new AtomicInteger();
        List<Future<AttemptStartResponseDTO>> futures = new ArrayList<>();
        for (UserDetails u : many) {
            futures.add(pool.submit(() -> {
                startLine.await();
                try { return engine.startAttempt(sharedQuiz.getId(), u.getUserId()); }
                catch (Exception ex) { failures.incrementAndGet(); throw ex; }
            }));
        }
        startLine.countDown();
        List<AttemptStartResponseDTO> results = new ArrayList<>();
        for (var f : futures) results.add(f.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(failures.get()).isZero();
        assertThat(results.stream().map(AttemptStartResponseDTO::getAttemptId).distinct().count()).isEqualTo(n);
        for (UserDetails u : many) {
            var own = exposures.findByUserDetailsIdAndExamCategory(u.getId(), "TGPSC_ASO");
            assertThat(own).hasSize(150).allMatch(e -> e.getUserDetailsId().equals(u.getId()));
        }
    }

    @Test void attemptAndExposureCommitAtomicallyAFailureInExposureRecordingRollsBackTheAsoAttemptToo() throws Exception {
        Quiz quiz = createGenuinelyDynamicAsoQuiz(7, "ENGLISH", "PAPER_I");
        QuestionExposureRepository failing = org.mockito.Mockito.mock(QuestionExposureRepository.class);
        org.mockito.Mockito.when(failing.save(org.mockito.ArgumentMatchers.any()))
            .thenThrow(new RuntimeException("synthetic unrelated DB failure"));
        ReflectionTestUtils.setField(engine, "questionExposureRepository", failing);

        assertThatThrownBy(() -> engine.startAttempt(quiz.getId(), student.getUserId()))
            .isInstanceOf(RuntimeException.class);

        long attemptCount = attempts.findByUserDetails_IdOrderByStartedAtDesc(student.getId()).stream()
            .filter(a -> a.getQuiz().getId().equals(quiz.getId())).count();
        assertThat(attemptCount).isZero();
    }

    @Test void requireAsoReadyRejectsAnAttemptWhoseBoundContentVersionChanged() throws Exception {
        Quiz quiz = createGenuinelyDynamicAsoQuiz(8, "ENGLISH", "PAPER_I");
        ReflectionTestUtils.setField(engine, "questionExposureRepository", exposures);
        var start = engine.startAttempt(quiz.getId(), student.getUserId());

        // Simulate a successor bank swap -- the same technique
        // GdRealPostgresConcurrencyTest's own staleness tests use.
        ReflectionTestUtils.setField(source, "bankSha", "f".repeat(64));

        assertThatThrownBy(() -> engine.getAttemptState(start.getAttemptId(), student.getUserId()))
            .isInstanceOf(com.togsyn.tech.exception.AttemptExpiredException.class)
            .hasMessageContaining("ASO scored access blocked");
    }

    record AttemptStartResponseAndError(AttemptStartResponseDTO response, Exception error) {}
}
