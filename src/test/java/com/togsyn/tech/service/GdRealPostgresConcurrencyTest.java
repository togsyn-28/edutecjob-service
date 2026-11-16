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
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

/** Phase 5, Part A points 2-4 -- the full attempt lifecycle, concurrency and
 * transaction-rollback behavior, proven against a REAL, disposable
 * PostgreSQL database (not mocked repositories) -- a real unique-constraint
 * violation under genuine concurrent threads/connections, not a simulated
 * one. Uses @DataJpaTest (real JPA/transaction infrastructure only, not the
 * full application context -- Keycloak/S3/external job APIs are unrelated
 * to this and would only make the test fragile) plus @Import(QuizService.class)
 * so QuizService is a REAL Spring-managed, @Transactional-proxied bean (its
 * own self-injection resolves for real here, unlike the mocked-repository
 * unit tests elsewhere in this suite).
 *
 * @Transactional(NOT_SUPPORTED) at class level disables @DataJpaTest's
 * default per-test-method auto-rollback -- required so that fixture rows
 * this test's own (main) thread inserts are actually COMMITTED and visible
 * to the SEPARATE connections/transactions the concurrent worker threads
 * below open when calling the real QuizService bean. */
@DataJpaTest
@Import({QuizService.class, CertificateService.class, GdQuestionBankService.class, AsoQuestionBankService.class})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DirtiesContext
class GdRealPostgresConcurrencyTest {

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

    GdQuestionBankService source;
    UserDetails student;

    @BeforeEach void setup() throws Exception {
        // The 20261115 migration's partial unique indexes -- Hibernate's
        // ddl-auto creates ordinary (non-partial) tables/columns from the
        // entities, but has no JPA annotation for a partial WHERE-clause
        // index, so these are applied by hand on top, exactly as they would
        // be during a real authorized deployment.
        jdbc.execute("CREATE UNIQUE INDEX IF NOT EXISTS uq_attempts_quiz_user_inprogress ON attempts (quiz_id, user_details_id) WHERE status = 'IN_PROGRESS'");
        jdbc.execute("CREATE UNIQUE INDEX IF NOT EXISTS uq_question_exposures_attempt_question ON question_exposures (attempt_id, question_id)");
        // @Transactional(NOT_SUPPORTED) above means nothing auto-rolls-back
        // between test methods (deliberately -- see the class Javadoc), so
        // each test starts from a genuinely clean slate by hand instead.
        jdbc.execute("TRUNCATE question_exposures, attempt_answers, attempts, question_options, questions, quizzes, user_role, roles, user_details CASCADE");

        source = new GdQuestionBankService();
        new GdAiAssistedReviewFixture(root).pin(source);
        ReflectionTestUtils.setField(engine, "gdQuestionBankService", source);
        // engine's "self" field was autowired by Spring itself (real bean,
        // real proxy) -- not touched here.

        Role aspirant = roles.save(role("role_aspirant"));
        student = users.save(newUser("student-" + UUID.randomUUID()));
        UserRole link = new UserRole(); link.setUserDetails(student); link.setRole(aspirant);
        userRoles.save(link);
    }

    /** Mirrors GdDynamicAssemblyService.encodeBinding() (ai-service) exactly --
     * createDynamicQuiz() above actually produces a STATIC-form binding
     * (source.prepare(formId,...)); this builds a genuinely DYNAMIC-shaped
     * one, so language-switching through requireGdReady()/gdPresentation()'s
     * resolveDynamicBinding() branch is exercised against real Postgres,
     * not just the static path's inLanguage()/selectBound(). */
    String dynamicBinding(List<String> questionIds, String language) throws Exception {
        String bankSha = (String) ReflectionTestUtils.getField(source, "bankSha");
        String aiReviewSha = (String) ReflectionTestUtils.getField(source, "aiReviewSha");
        var json = new com.fasterxml.jackson.databind.ObjectMapper();
        var node = json.createObjectNode();
        node.put("mode", "DYNAMIC").put("approvedBankVersionId", bankSha).put("language", language);
        var ids = node.putArray("questionIds"); questionIds.forEach(ids::add);
        node.put("scoringMode", GdQuestionBankService.PRACTICE_MODE).put("scoringPolicyId", GdQuestionBankService.PRACTICE_ID)
            .put("scoringPolicyVersion", GdQuestionBankService.PRACTICE_VERSION)
            .put("contentApprovalSha256", aiReviewSha).put("contentReviewType", GdQuestionBankService.REVIEW_TYPE_AI);
        return json.writeValueAsString(node);
    }

    Quiz createGenuinelyDynamicQuiz(long quizIdSeed, String language) throws Exception {
        List<String> ids = new ArrayList<>();
        String[] subjects = {"GK", "GENERAL_SCIENCE", "MATHS", "LOGICAL_REASONING"};
        int[] counts = {15, 15, 15, 5};
        for (int s = 0; s < 4; s++) for (int i = 0; i < counts[s]; i++) ids.add(subjects[s] + "-SYNTHETIC-" + i);
        String binding = dynamicBinding(ids, language);

        Quiz quiz = new Quiz();
        quiz.setTitle("Real-Postgres dynamic GD " + quizIdSeed);
        quiz.setDurationSeconds(3600); quiz.setSubCategory("AGNIVEER_GD"); quiz.setCategory("COMPETITIVE_EXAM");
        quiz.setOwnerUserDetails(student); quiz.setGenerationStatus("READY"); quiz.setGdSourceBinding(binding);
        quiz = quizzes.save(quiz);
        int order = 0;
        for (String id : ids) {
            var item = source.questionContent(id, language);
            Question q = new Question();
            q.setQuiz(quiz); q.setOrderIndex(++order); q.setSection(item.section()); q.setPrompt(item.prompt());
            q.setExplanation(item.explanation()); q.setPoints(item.points()); q.setNegativeMarkingFraction(item.negativeFraction());
            q.setSourceQuestionId(item.sourceId());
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

    static final java.util.concurrent.atomic.AtomicLong NEXT_ROLE_ID = new java.util.concurrent.atomic.AtomicLong(1);
    Role role(String code) { Role r = new Role(); r.setRoleId(NEXT_ROLE_ID.getAndIncrement()); r.setRoleCode(code); r.setRoleName(code); return r; }
    UserDetails newUser(String userId) { UserDetails u = new UserDetails(); u.setUserId(userId); u.setActive(true); return u; }

    Quiz createDynamicQuiz(long ordinalForUniquePrompts) throws Exception {
        var selected = source.prepare(String.format("M3B-AGNIVEER_GD-%02d-R2", (ordinalForUniquePrompts % 20) + 1), "ENGLISH");
        Quiz quiz = new Quiz();
        quiz.setTitle("Real-Postgres GD " + ordinalForUniquePrompts);
        quiz.setDurationSeconds(3600); quiz.setSubCategory("AGNIVEER_GD"); quiz.setCategory("COMPETITIVE_EXAM");
        quiz.setOwnerUserDetails(student); quiz.setGenerationStatus("READY"); quiz.setGdSourceBinding(selected.binding());
        quiz = quizzes.save(quiz);
        int order = 0;
        List<Question> qs = new ArrayList<>();
        for (var item : selected.items()) {
            Question q = new Question();
            q.setQuiz(quiz); q.setOrderIndex(++order); q.setSection(item.section()); q.setPrompt(item.prompt());
            q.setExplanation(item.explanation()); q.setPoints(item.points()); q.setNegativeMarkingFraction(item.negativeFraction());
            q.setSourceQuestionId(item.sourceId());
            List<QuestionOption> opts = new ArrayList<>();
            for (var option : item.options()) {
                QuestionOption op = new QuestionOption(); op.setQuestion(q); op.setText(option.text());
                op.setCorrect(option.id().equals(item.correctOptionId())); opts.add(op);
            }
            q.setOptions(opts);
            qs.add(questions.save(q));
        }
        return quiz;
    }

    @Test void twoConcurrentStartAttemptCallsForTheSameQuizAndStudentProduceExactlyOneAttemptAndOneExposureSet() throws Exception {
        Quiz quiz = createDynamicQuiz(1);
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
        // Both calls must resolve to the SAME attempt -- whichever thread's
        // insert actually won the race, the other recovers to it rather
        // than erroring or creating a second one.
        assertThat(r1.response.getAttemptId()).isEqualTo(r2.response.getAttemptId());

        long attemptCount = attempts.findByUserDetails_IdOrderByStartedAtDesc(student.getId()).stream()
            .filter(a -> a.getQuiz().getId().equals(quiz.getId())).count();
        assertThat(attemptCount).isEqualTo(1);

        List<QuestionExposure> recorded = exposures.findByUserDetailsIdAndExamCategory(student.getId(), "AGNIVEER_GD");
        assertThat(recorded).hasSize(50); // exactly one full set, never duplicated by the loser
        assertThat(recorded.stream().map(QuestionExposure::getQuestionId).distinct().count()).isEqualTo(50);

        // Full lifecycle continues against the same real database -- answer,
        // submit, score, result, correct-answer-not-exposed, cross-student
        // isolation -- not just attempt creation.
        Long attemptId = r1.response.getAttemptId();
        Long firstQuestionId = jdbc.queryForObject(
            "SELECT id FROM questions WHERE quiz_id = ? ORDER BY order_index ASC LIMIT 1", Long.class, quiz.getId());
        Long correctOptionId = jdbc.queryForObject(
            "SELECT id FROM question_options WHERE question_id = ? AND is_correct = true LIMIT 1", Long.class, firstQuestionId);
        var answerDto = new com.togsyn.tech.dto.SubmitAnswerRequestDTO();
        answerDto.setQuestionId(firstQuestionId); answerDto.setSelectedOptionId(correctOptionId);
        engine.submitAnswer(attemptId, student.getUserId(), answerDto);

        String stateJson = new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules()
            .writeValueAsString(engine.getAttemptState(attemptId, student.getUserId()));
        for (String forbidden : List.of("correctOptionId", "isCorrect", "gdSourceBinding")) assertThat(stateJson).doesNotContain(forbidden);

        var result = engine.submitAttempt(attemptId, student.getUserId());
        assertThat(result.getTotalScore()).isEqualTo(1);
        assertThat(result.getAnswers()).hasSize(50);

        assertThatThrownBy(() -> engine.getAttemptResult(attemptId, "someone-else"))
            .isInstanceOf(com.togsyn.tech.exception.UnauthorizedAccessException.class);
    }

    @Test void tenConcurrentStartAttemptCallsAcrossDifferentStudentsEachGetTheirOwnIsolatedAttemptAndExposure() throws Exception {
        Quiz sharedQuiz = createDynamicQuiz(2);
        sharedQuiz.setOwnerUserDetails(null); // shared/seeded, attemptable by anyone
        quizzes.save(sharedQuiz);
        ReflectionTestUtils.setField(engine, "questionExposureRepository", exposures);

        int n = 10;
        List<UserDetails> many = new ArrayList<>();
        Role aspirant = roles.findByRoleCode("role_aspirant").orElseThrow();
        for (int i = 0; i < n; i++) {
            UserDetails u = users.save(newUser("concurrent-student-" + i + "-" + UUID.randomUUID()));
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
            var own = exposures.findByUserDetailsIdAndExamCategory(u.getId(), "AGNIVEER_GD");
            assertThat(own).hasSize(50).allMatch(e -> e.getUserDetailsId().equals(u.getId()));
        }
    }

    @Test void attemptAndExposureCommitAtomicallyAFailureInExposureRecordingRollsBackTheAttemptToo() throws Exception {
        Quiz quiz = createDynamicQuiz(3);
        // A repository that fails on save -- simulates a genuine, unrelated
        // DB-level failure during exposure recording (not the unique-index
        // race, a different fault), proving the WHOLE transaction rolls
        // back, not just the exposure half of it. Real Postgres transaction
        // semantics, not a mocked "exception propagates" assertion.
        QuestionExposureRepository failing = org.mockito.Mockito.mock(QuestionExposureRepository.class);
        org.mockito.Mockito.when(failing.save(org.mockito.ArgumentMatchers.any()))
            .thenThrow(new RuntimeException("synthetic unrelated DB failure"));
        ReflectionTestUtils.setField(engine, "questionExposureRepository", failing);

        assertThatThrownBy(() -> engine.startAttempt(quiz.getId(), student.getUserId()))
            .isInstanceOf(RuntimeException.class);

        long attemptCount = attempts.findByUserDetails_IdOrderByStartedAtDesc(student.getId()).stream()
            .filter(a -> a.getQuiz().getId().equals(quiz.getId())).count();
        assertThat(attemptCount).isZero(); // real rollback -- the Attempt row never actually committed
    }

    @Test void repeatedStartAttemptCallsForAnAlreadyStartedAttemptNeverDuplicateExposureRows() throws Exception {
        Quiz quiz = createDynamicQuiz(4);
        ReflectionTestUtils.setField(engine, "questionExposureRepository", exposures);

        var first = engine.startAttempt(quiz.getId(), student.getUserId());
        for (int i = 0; i < 5; i++) {
            var again = engine.startAttempt(quiz.getId(), student.getUserId());
            assertThat(again.getAttemptId()).isEqualTo(first.getAttemptId());
        }

        assertThat(exposures.findByUserDetailsIdAndExamCategory(student.getId(), "AGNIVEER_GD")).hasSize(50);
    }

    @Test void languageSwitchingOnAGenuinelyDynamicallyBoundAttemptWorksAgainstRealPostgres() throws Exception {
        Quiz quiz = createGenuinelyDynamicQuiz(5, "ENGLISH");
        ReflectionTestUtils.setField(engine, "questionExposureRepository", exposures);

        var start = engine.startAttempt(quiz.getId(), student.getUserId());
        assertThat(start.getQuestions()).hasSize(50);
        assertThat(start.getQuestions()).noneMatch(q -> q.getPrompt().contains("కృత్రిమ"));

        var switched = engine.getAttemptState(start.getAttemptId(), student.getUserId(), "TELUGU");
        assertThat(switched.getQuestions()).allMatch(q -> q.getPrompt().contains("కృత్రిమ"));

        // Switching back to English must still resolve correctly too --
        // not a one-way, cache-only operation.
        var switchedBack = engine.getAttemptState(start.getAttemptId(), student.getUserId(), "ENGLISH");
        assertThat(switchedBack.getQuestions()).noneMatch(q -> q.getPrompt().contains("కృత్రిమ"));
    }

    record AttemptStartResponseAndError(AttemptStartResponseDTO response, Exception error) {}
}
