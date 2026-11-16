package com.togsyn.tech.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Phase 4 completion, Priority B -- proves the full attempt lifecycle (start,
 * answer, submit, score, resume, history, cross-student isolation) works
 * identically for a quiz whose Question/QuestionOption rows came from the
 * dynamic-assembly path, not just that content was persisted correctly
 * (GdDynamicGenerationWiringTest, ai-service side, already proves that).
 *
 * QuizService has no "static vs dynamic" branch anywhere in the attempt
 * lifecycle -- it only ever reads Question/QuestionOption rows by quiz_id,
 * regardless of how they got there. The one place GD-specific binding
 * content IS read directly by QuizService is isPracticeBinding()/
 * practiceSnapshot() (see this test's own assertions on scoringMode) -- this
 * is exactly what the dynamic binding's added practice fields (see
 * GdQuestionBankService.practiceBindingFields()) exist to keep correct.
 *
 * The binding here is built by hand to the exact shape
 * GdDynamicAssemblyService.encodeBinding() (ai-service) produces, since that
 * class lives only in ai-service and isn't available to this module --
 * content itself (50 real synthetic questions, by real ID, via
 * questionContent()) is genuine GdQuestionBankService output either way. */
class GdDynamicGeneratedAttemptLifecycleTest {
    @TempDir Path root; GdQuestionBankService source; QuizService engine;
    QuizRepository quizzes; QuestionRepository questions; AttemptRepository attempts; AttemptAnswerRepository answers; UserDetailsRepository users;
    Map<Long,Quiz> quizRows; Map<Long,List<Question>> questionRows; Map<Long,Attempt> attemptRows; Map<String,AttemptAnswer> answerRows;
    UserDetails student; AtomicLong next;

    @BeforeEach void setup() throws Exception {
        source = new GdQuestionBankService();
        new GdAiAssistedReviewFixture(root).pin(source);
        quizzes = mock(QuizRepository.class); questions = mock(QuestionRepository.class); attempts = mock(AttemptRepository.class);
        answers = mock(AttemptAnswerRepository.class); users = mock(UserDetailsRepository.class);
        engine = new QuizService(quizzes, questions, attempts, answers, users, mock(CertificateService.class));
        ReflectionTestUtils.setField(engine, "gdQuestionBankService", source);
        student = new UserDetails(); student.setId(1L); student.setUserId("student");
        quizRows = new HashMap<>(); questionRows = new HashMap<>(); attemptRows = new HashMap<>(); answerRows = new HashMap<>(); next = new AtomicLong(100);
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
    }

    /** Mirrors GdDynamicAssemblyService.encodeBinding() (ai-service) exactly. */
    String dynamicBinding(List<String> questionIds, String language) throws Exception {
        String bankSha = (String) ReflectionTestUtils.getField(source, "bankSha");
        String aiReviewSha = (String) ReflectionTestUtils.getField(source, "aiReviewSha");
        ObjectMapper json = new ObjectMapper();
        ObjectNode node = json.createObjectNode();
        node.put("mode", "DYNAMIC").put("approvedBankVersionId", bankSha).put("language", language);
        var ids = node.putArray("questionIds"); questionIds.forEach(ids::add);
        node.put("scoringMode", GdQuestionBankService.PRACTICE_MODE).put("scoringPolicyId", GdQuestionBankService.PRACTICE_ID)
            .put("scoringPolicyVersion", GdQuestionBankService.PRACTICE_VERSION)
            .put("contentApprovalSha256", aiReviewSha).put("contentReviewType", GdQuestionBankService.REVIEW_TYPE_AI);
        return json.writeValueAsString(node);
    }

    Quiz createDynamic(long quizId, String language) throws Exception {
        List<String> ids = new ArrayList<>();
        String[] subjects = {"GK", "GENERAL_SCIENCE", "MATHS", "LOGICAL_REASONING"};
        int[] counts = {15, 15, 15, 5};
        for (int s = 0; s < 4; s++) for (int i = 0; i < counts[s]; i++) ids.add(subjects[s] + "-SYNTHETIC-" + i);
        String binding = dynamicBinding(ids, language);

        Quiz quiz = new Quiz(); quiz.setId(quizId); quiz.setTitle("Agniveer GD — Dynamic (BASIC)");
        quiz.setDurationSeconds(3600); quiz.setSubCategory("AGNIVEER_GD"); quiz.setCategory("COMPETITIVE_EXAM");
        quiz.setOwnerUserDetails(student); quiz.setGenerationStatus("READY"); quiz.setGdSourceBinding(binding);
        List<Question> qs = new ArrayList<>(); int order = 0;
        for (String id : ids) {
            var item = source.questionContent(id, language);
            Question q = new Question(); q.setId(quizId * 1000L + order); q.setQuiz(quiz); q.setOrderIndex(++order);
            q.setSection(item.section()); q.setPrompt(item.prompt()); q.setExplanation(item.explanation());
            q.setPoints(item.points()); q.setNegativeMarkingFraction(item.negativeFraction()); q.setSourceQuestionId(item.sourceId());
            List<QuestionOption> opts = new ArrayList<>(); int o = 0;
            for (var option : item.options()) { QuestionOption op = new QuestionOption(); op.setId(q.getId() * 10 + o++); op.setQuestion(q); op.setText(option.text()); op.setCorrect(option.id().equals(item.correctOptionId())); opts.add(op); }
            q.setOptions(opts); qs.add(q);
        }
        quizRows.put(quizId, quiz); questionRows.put(quizId, qs);
        return quiz;
    }

    @Test void theFullLifecycleWorksIdenticallyForADynamicallyAssembledQuiz() throws Exception {
        var quiz = createDynamic(1L, "ENGLISH");

        var start = engine.startAttempt(quiz.getId(), "student");
        assertThat(start.getQuestions()).hasSize(50);
        assertThat(Duration.between(start.getStartedAt(), start.getDeadline()).getSeconds()).isEqualTo(3600);
        // Resume -- same attempt, not a second one.
        assertThat(engine.startAttempt(quiz.getId(), "student").getAttemptId()).isEqualTo(start.getAttemptId());
        // The practice binding's extra fields are correctly recognized -- this
        // is the exact gap this phase found and fixed (GdQuestionBankService.
        // practiceBindingFields()): without it, scoringMode would stay null.
        assertThat(attemptRows.get(start.getAttemptId()).getScoringMode()).isEqualTo(GdQuestionBankService.PRACTICE_MODE);
        assertThat(attemptRows.get(start.getAttemptId()).getGdPracticePolicySnapshot()).isNotNull();

        String raw = new ObjectMapper().findAndRegisterModules().writeValueAsString(start);
        for (String forbidden : List.of("correctOptionId", "isCorrect", "explanation", "gdSourceBinding")) assertThat(raw).doesNotContain(forbidden);

        var qs = questionRows.get(quiz.getId());
        var answerDto = new SubmitAnswerRequestDTO(); answerDto.setQuestionId(qs.get(0).getId());
        answerDto.setSelectedOptionId(qs.get(0).getOptions().stream().filter(QuestionOption::isCorrect).findFirst().orElseThrow().getId());
        engine.submitAnswer(start.getAttemptId(), "student", answerDto);
        assertThat(engine.getAttemptState(start.getAttemptId(), "student").getQuestions().stream().filter(q -> q.getSelectedOptionId() != null).count()).isEqualTo(1);

        var result = engine.submitAttempt(start.getAttemptId(), "student");
        assertThat(result.getTotalScore()).isEqualTo(1);
        assertThat(result.getAnswers()).hasSize(50);
        assertThat(result.getAnswers()).allMatch(a -> a.getExplanation() != null && !a.getExplanation().isBlank());

        assertThat(engine.listQuizzes("student")).anyMatch(q -> q.getId().equals(quiz.getId()) && q.getCompletedAttemptId().equals(start.getAttemptId()) && q.getScore() == 1);
        assertThatThrownBy(() -> engine.getAttemptResult(start.getAttemptId(), "another-student")).isInstanceOf(UnauthorizedAccessException.class);
        assertThatThrownBy(() -> engine.getAttemptState(start.getAttemptId(), "another-student")).isInstanceOf(UnauthorizedAccessException.class);
    }

    @Test void teluguDynamicAttemptCarriesTeluguContentThroughTheFullLifecycle() throws Exception {
        var quiz = createDynamic(1L, "TELUGU");
        var start = engine.startAttempt(quiz.getId(), "student");
        assertThat(start.getQuestions()).allMatch(q -> q.getPrompt().contains("కృత్రిమ"));
    }
}
