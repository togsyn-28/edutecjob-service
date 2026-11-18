package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.AttemptExpiredException;
import com.togsyn.tech.exception.AttemptNotFoundException;
import com.togsyn.tech.exception.QuizAlreadyAttemptedException;
import com.togsyn.tech.exception.QuizNotFoundException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.repo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

// The one rule that matters most here: the client-side countdown timer is
// cosmetic only. Every deadline check below is computed server-side from
// Attempt.startedAt + Quiz.durationSeconds -- a candidate cannot extend
// their own time limit by manipulating the frontend.
@Service
@RequiredArgsConstructor
@Slf4j
public class QuizService {

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final AttemptRepository attemptRepository;
    private final AttemptAnswerRepository attemptAnswerRepository;
    private final UserDetailsRepository userDetailsRepository;
    private final CertificateService certificateService;
    @org.springframework.beans.factory.annotation.Value("${academy.aso.scored-enabled:false}")
    private boolean asoScoredEnabled;
    @org.springframework.beans.factory.annotation.Autowired
    private GdQuestionBankService gdQuestionBankService;
    @org.springframework.beans.factory.annotation.Autowired
    private AsoQuestionBankService asoQuestionBankService;
    // Field-injected (not a constructor param) for the same reason
    // gdQuestionBankService above is -- several existing tests construct
    // QuizService directly with the original constructor argument list; a new
    // required constructor param would break all of them for no benefit, since
    // this (like that field) is also set reflectively in tests that need it
    // (see GdQuestionExposureRecordingTest) and defaults to null harmlessly wherever
    // GD's dynamic-assembly feature flag is off (no code path reads it then).
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.togsyn.tech.repo.QuestionExposureRepository questionExposureRepository;
    // ASO uses an explicit UTC clock irrespective of the developer machine zone.
    // Other exams retain their existing clock behavior.
    private static LocalDateTime nowFor(Quiz quiz) {
        return GdQuestionBankService.isGd(quiz.getSubCategory()) || com.togsyn.tech.utility.AsoPaperPolicy.isAso(quiz.getSubCategory())
                ? LocalDateTime.now(ZoneOffset.UTC) : LocalDateTime.now();
    }
    // "AI_ASSISTED_AUTOMATED" -- must match AsoQuestionBankService.REVIEW_TYPE_AI
    // in ai-service (the service that actually writes this field into a
    // binding at generation time via AsoDynamicAssemblyService.encodeBinding()).
    // Not referenced as a shared constant because this edutecjob-service copy
    // of AsoQuestionBankService never builds bindings and has no need for the
    // constant otherwise -- duplicating the literal here is the same tradeoff
    // already accepted for the two services' otherwise-identical copies of
    // AsoQuestionBankService itself.
    private static final String ASO_REVIEW_TYPE_AI_ASSISTED = "AI_ASSISTED_AUTOMATED";

    private void requireAsoEnabled(Quiz quiz) {
        if (!com.togsyn.tech.utility.AsoPaperPolicy.isAso(quiz.getSubCategory())) return;
        if (asoScoredEnabled) return;
        // A quiz generated under the AI-reviewed practice pathway carries its
        // own permanent, per-attempt record of that fact (contentReviewType,
        // written once at generation time) -- this is intentionally read from
        // the quiz's own binding rather than from live config, so a later
        // config change can never retroactively flip what an already-generated
        // attempt is allowed to do. Official/scored access still requires
        // asoScoredEnabled unconditionally, exactly as before.
        if (isAiAssistedPracticeBinding(quiz.getAsoSourceBinding())) return;
        throw new AttemptExpiredException("ASO scored access disabled: official marking and content review pending");
    }

    private static boolean isAiAssistedPracticeBinding(String asoSourceBinding) {
        if (asoSourceBinding == null) return false;
        try {
            String reviewType = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(asoSourceBinding).path("contentReviewType").asText(null);
            return ASO_REVIEW_TYPE_AI_ASSISTED.equals(reviewType);
        } catch (Exception ex) {
            return false;
        }
    }

    private void requireGdReady(Quiz quiz) {
        if (!GdQuestionBankService.isGd(quiz.getSubCategory())) return;
        try {
            // A dynamic-assembly binding's "source of truth" is the exact
            // question IDs it names, re-fetched (never re-selected) via
            // resolveDynamicBinding() -- forNewGeneration=false, since this
            // runs on every subsequent attempt operation (start, resume,
            // submit), not just once at generation time; see that method's
            // own Javadoc on why that distinction matters here specifically.
            // A static binding's source of truth is still its own form, via
            // selectBound(), completely unchanged.
            var source = GdQuestionBankService.isDynamicBinding(quiz.getGdSourceBinding())
                ? gdQuestionBankService.resolveDynamicBinding(quiz.getGdSourceBinding(), false)
                : gdQuestionBankService.selectBound(quiz.getGdSourceBinding());
            var persisted = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(quiz.getId());
            if (!Integer.valueOf(3600).equals(quiz.getDurationSeconds()) || persisted.size()!=50 || source.items().size()!=50)
                throw new IllegalStateException("GD structure changed");
            for (int i=0;i<50;i++) {
                Question q=persisted.get(i);var expected=source.items().get(i);
                if (!Objects.equals(q.getSection(),expected.section()) || !Objects.equals(q.getPrompt(),expected.prompt())
                    || !Objects.equals(q.getExplanation(),expected.explanation()) || !Objects.equals(q.getPoints(),expected.points())
                    || !Objects.equals(q.getNegativeMarkingFraction(),expected.negativeFraction()) || !Integer.valueOf(i+1).equals(q.getOrderIndex()))
                    throw new IllegalStateException("GD copied question changed");
                Set<String> actual=new HashSet<>(), wanted=new HashSet<>();
                if(q.getOptions()==null || q.getOptions().size()!=4) throw new IllegalStateException("GD copied options changed");
                for(var o:q.getOptions())actual.add(o.getText()+"\u0000"+o.isCorrect());
                for(var o:expected.options())wanted.add(o.text()+"\u0000"+o.id().equals(expected.correctOptionId()));
                if(!actual.equals(wanted))throw new IllegalStateException("GD copied answer changed");
            }
        } catch (IllegalStateException ex) {
            throw new AttemptExpiredException("GD scored access blocked: verified source, marking and approvals required");
        }
    }

    /** ASO equivalent of requireGdReady() -- no-op for any non-ASO quiz, and
     * also a no-op when asoSourceBinding is null (the existing static
     * 20-form-equivalent select() path has no stored binding to re-verify;
     * unchanged behavior). Only acts on a genuinely dynamic ASO binding:
     * re-fetches the exact questions it names (always one paper's worth,
     * 150 -- never re-selects) via
     * AsoQuestionBankService.resolveDynamicBinding(), in the binding's own
     * stored generation language (not whatever display language the
     * attempt happens to be in right now -- that would make this structural
     * check depend on presentation state, which is a separate concern; see
     * asoPresentation() below for display-language handling), and confirms
     * the persisted Question/QuestionOption rows still match it exactly. */
    private void requireAsoReady(Quiz quiz) {
        if (!com.togsyn.tech.utility.AsoPaperPolicy.isAso(quiz.getSubCategory())) return;
        if (quiz.getAsoSourceBinding() == null) return;
        try {
            String generationLanguage = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(quiz.getAsoSourceBinding()).path("language").asText();
            var source = asoQuestionBankService.resolveDynamicBinding(quiz.getAsoSourceBinding(), generationLanguage);
            var persisted = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(quiz.getId());
            // A dynamic ASO binding always scopes generation to exactly one
            // paper -- see AsoDynamicAssemblyService.assembleForNewAttempt(),
            // which requires a single paperId -- so this is always the
            // single-paper (150-question/PAPER_SECONDS) shape. The combined
            // two-paper/18000-second shape belongs only to the separate
            // static select() path, which has no binding at all and already
            // returned above before reaching this check.
            if (!com.togsyn.tech.utility.AsoPaperPolicy.isSinglePaper(quiz.getDurationSeconds())
                    || persisted.size() != source.size())
                throw new IllegalStateException("ASO structure changed");
            for (int i = 0; i < source.size(); i++) {
                Question q = persisted.get(i);
                var expected = source.get(i);
                if (!Objects.equals(q.getSection(), expected.paperId()) || !Objects.equals(q.getPrompt(), expected.prompt())
                    || !Objects.equals(q.getExplanation(), expected.explanation()) || !Integer.valueOf(expected.correctMarks()).equals(q.getPoints())
                    || !Double.valueOf(expected.negativeFraction()).equals(q.getNegativeMarkingFraction()) || !Integer.valueOf(i + 1).equals(q.getOrderIndex()))
                    throw new IllegalStateException("ASO copied question changed");
                Set<String> actual = new HashSet<>(), wanted = new HashSet<>();
                if (q.getOptions() == null || q.getOptions().size() != 4) throw new IllegalStateException("ASO copied options changed");
                for (var o : q.getOptions()) actual.add(o.getText() + "\u0000" + o.isCorrect());
                for (var o : expected.options()) wanted.add(o.text() + "\u0000" + o.id().equals(expected.correctOptionId()));
                if (!actual.equals(wanted)) throw new IllegalStateException("ASO copied answer changed");
            }
        } catch (AttemptExpiredException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AttemptExpiredException("ASO scored access blocked: verified source, marking and approvals required");
        }
    }

    // GD practice is aspirant-only. Scoped to the GD practice binding
    // specifically (not every GD quiz, and not any other category) so this
    // never touches quiz-taking for any other role/exam on the platform.
    // Gated at attempt creation only -- an attempt can't exist for a non-
    // aspirant once this holds, so result/history reads stay covered via
    // the existing per-attempt ownership check without re-checking the role
    // on every read (which would risk blocking a user's own past results if
    // a role mapping ever changed after they legitimately practiced).
    private void requireAspirantForGdPractice(Quiz quiz, UserDetails userDetails) {
        if (!GdQuestionBankService.isGd(quiz.getSubCategory())) return;
        if (!gdQuestionBankService.isPracticeBinding(quiz.getGdSourceBinding())) return;
        // Admin accounts can access GD practice the same as aspirants, per explicit
        // founder instruction -- e.g. for the owner's own account to smoke-test a
        // newly activated form without needing a separate aspirant-role identity.
        if (!userDetailsRepository.isAspirantRole(userDetails.getId()) && !userDetailsRepository.isAdmin(userDetails.getId())) {
            throw new UnauthorizedAccessException("GD practice requires the aspirant role");
        }
    }

    @Transactional
    public List<QuizSummaryDTO> listQuizzes(String callerUserId) {
        UserDetails userDetails = userDetailsRepository.findByUserId(callerUserId);

        List<QuizSummaryDTO> result = new ArrayList<>();
        // The caller's own generated quizzes first -- including still-
        // GENERATING and FAILED ones, so a paid/free generation never just
        // disappears from view the moment it leaves the generate page.
        if (userDetails != null) {
            quizRepository.findByOwnerUserDetails_IdOrderByIdDesc(userDetails.getId())
                    .forEach(quiz -> result.add(toSummaryDTO(quiz, userDetails, true)));
        }

        // Then shared/seeded quizzes -- a private, paid AI-generated quiz
        // must never appear in another user's list. See QuizRepository.
        quizRepository.findByOwnerUserDetailsIsNullAndGenerationStatus(QuizGenerationStatus.READY.name())
                .stream().filter(quiz -> !GdQuestionBankService.isGd(quiz.getSubCategory()))
                .forEach(quiz -> result.add(toSummaryDTO(quiz, userDetails, false)));

        return result;
    }

    private QuizSummaryDTO toSummaryDTO(Quiz quiz, UserDetails userDetails, boolean mine) {
        QuizSummaryDTO dto = new QuizSummaryDTO();
        dto.setId(quiz.getId());
        dto.setTitle(quiz.getTitle());
        if(GdQuestionBankService.isGd(quiz.getSubCategory())&&gdQuestionBankService.isPracticeBinding(quiz.getGdSourceBinding())) {
            dto.setScoringMode(GdQuestionBankService.PRACTICE_MODE);dto.setScoringPolicyId(GdQuestionBankService.PRACTICE_ID);dto.setScoringPolicyVersion(GdQuestionBankService.PRACTICE_VERSION);dto.setScoringDisclaimer(GdQuestionBankService.PRACTICE_LABEL);
        }
        dto.setDurationSeconds(quiz.getDurationSeconds());
        dto.setMine(mine);
        dto.setGenerationStatus(quiz.getGenerationStatus());

        if (!QuizGenerationStatus.READY.name().equals(quiz.getGenerationStatus())) {
            // Still generating or failed -- there are no questions/attempts
            // to report yet.
            dto.setQuestionCount(0);
            return dto;
        }
        dto.setQuestionCount(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(quiz.getId()).size());
        if (userDetails == null) {
            return dto;
        }

        findResumableAttempt(quiz, userDetails).ifPresent(a -> dto.setInProgressAttemptId(a.getId()));
        attemptRepository.findFirstByQuiz_IdAndUserDetails_IdOrderByStartedAtDesc(quiz.getId(), userDetails.getId())
                .filter(a -> !QuizAttemptStatus.IN_PROGRESS.name().equals(a.getStatus()))
                .ifPresent(a -> {
                    dto.setCompletedAttemptId(a.getId());
                    dto.setScore(a.getScore());
                    if(practice(a)) {
                        dto.setScoringMode(a.getScoringMode());dto.setScoringPolicyId(a.getScoringPolicyId());dto.setScoringPolicyVersion(a.getScoringPolicyVersion());dto.setScoringDisclaimer(GdQuestionBankService.PRACTICE_LABEL);
                        var r=storedPracticeResult(a,false);dto.setCorrectCount(r.getCorrectCount());dto.setIncorrectCount(r.getIncorrectCount());dto.setUnansweredCount(r.getUnansweredCount());dto.setMaximumScore(50);dto.setPercentage(r.getPercentage());
                    }
                });
        return dto;
    }

    // Self-injected proxy reference -- needed ONLY so the retry below actually
    // goes through Spring's transactional proxy (a plain `this.foo()` call
    // bypasses @Transactional entirely; see QuizGenerationService's own
    // Javadoc on the identical self-invocation pitfall for @Async). @Lazy
    // breaks the circular-construction issue this would otherwise cause.
    @org.springframework.beans.factory.annotation.Autowired
    @org.springframework.context.annotation.Lazy
    private QuizService self;

    /** Not itself @Transactional -- startAttemptInTransaction() below is, and
     * this wrapper's only job is to retry in a genuinely NEW transaction if
     * that one lost a creation race. Catching DataIntegrityViolationException
     * INSIDE the same transaction would not work: Postgres aborts the whole
     * transaction after any failed statement, so no further query (including
     * the retry's own SELECT) could succeed in it even wrapped in a
     * try/catch -- only a fresh transaction can read what the race's winner
     * just committed. See the 20261115 migration's partial unique index,
     * which is what actually makes one side of the race fail at the DB
     * level rather than both silently creating duplicate attempts/exposure. */
    public AttemptStartResponseDTO startAttempt(Long quizId, String callerUserId) {
        // Falls back to `this` when self was never autowired -- true for
        // every existing test that builds a QuizService directly via `new`
        // rather than through the Spring context. Those tests never had a
        // real transactional proxy to begin with, so direct self-calls are
        // exactly as correct for them as calling straight through would be;
        // production always has `self` wired to the real proxy.
        QuizService proxy = self != null ? self : this;
        try {
            return proxy.startAttemptInTransaction(quizId, callerUserId);
        } catch (org.springframework.dao.DataIntegrityViolationException raceLost) {
            return proxy.resumeAfterLostCreationRace(quizId, callerUserId, raceLost);
        }
    }

    @Transactional
    public AttemptStartResponseDTO resumeAfterLostCreationRace(Long quizId, String callerUserId, RuntimeException original) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new QuizNotFoundException("Quiz not found: " + quizId));
        UserDetails userDetails = userDetailsRepository.findByUserId(callerUserId);
        if (userDetails == null) throw new UserNotFoundException("User not found: " + callerUserId);
        Optional<Attempt> winner = findResumableAttempt(quiz, userDetails);
        if (winner.isPresent()) return buildAttemptStartResponse(winner.get());
        throw original;
    }

    @Transactional
    public AttemptStartResponseDTO startAttemptInTransaction(Long quizId, String callerUserId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new QuizNotFoundException("Quiz not found: " + quizId));
        requireAsoEnabled(quiz);
        requireGdReady(quiz);
        requireAsoReady(quiz);
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(quiz.getSubCategory())) {
            var qs=questionRepository.findByQuiz_IdOrderByOrderIndexAsc(quizId);
            com.togsyn.tech.utility.AsoPaperPolicy.requireStructure(quiz.getDurationSeconds(),
                    qs.stream().filter(q->"PAPER_I".equals(q.getSection())).count(),
                    qs.stream().filter(q->"PAPER_II".equals(q.getSection())).count(),qs.size());
        }
        UserDetails userDetails = userDetailsRepository.findByUserId(callerUserId);
        if (userDetails == null) {
            throw new UserNotFoundException("User not found: " + callerUserId);
        }
        requireAspirantForGdPractice(quiz, userDetails);
        // A private (owned) quiz can only be attempted by the user who paid
        // to generate it -- and regardless of ownership, it must actually
        // be READY (not still generating, not failed).
        if (quiz.getOwnerUserDetails() != null && !quiz.getOwnerUserDetails().getUserId().equals(callerUserId)) {
            throw new UnauthorizedAccessException("This quiz does not belong to the caller");
        }
        if (!QuizGenerationStatus.READY.name().equals(quiz.getGenerationStatus())) {
            throw new AttemptExpiredException("This quiz isn't ready yet.");
        }

        // Idempotent by design -- a candidate re-clicking "Start Test" (or a
        // network hiccup causing a retry) resumes their existing attempt
        // with its ORIGINAL startedAt rather than silently creating a second
        // one with a fresh clock. Time spent away is not given back.
        Optional<Attempt> resumable = findResumableAttempt(quiz, userDetails);
        if (resumable.isPresent()) {
            return buildAttemptStartResponse(resumable.get());
        }

        // A private (paid) quiz is one attempt only -- once any attempt
        // (submitted or expired) exists for it, no new one is created even
        // though the old one is no longer "resumable." Shared/seeded quizzes
        // are meant to be retaken and skip this check entirely.
        if (quiz.getOwnerUserDetails() != null
                && attemptRepository.existsByQuiz_IdAndUserDetails_Id(quizId, userDetails.getId())) {
            throw new QuizAlreadyAttemptedException("You've already used your attempt for this test. Check your result, or generate a new one.");
        }

        Attempt attempt = new Attempt();
        attempt.setQuiz(quiz);
        attempt.setUserDetails(userDetails);
        attempt.setStartedAt(nowFor(quiz));
        attempt.setStatus(QuizAttemptStatus.IN_PROGRESS.name());
        if(GdQuestionBankService.isGd(quiz.getSubCategory())&&gdQuestionBankService.isPracticeBinding(quiz.getGdSourceBinding())) {
            attempt.setScoringMode(GdQuestionBankService.PRACTICE_MODE);attempt.setScoringPolicyId(GdQuestionBankService.PRACTICE_ID);attempt.setScoringPolicyVersion(GdQuestionBankService.PRACTICE_VERSION);
            attempt.setGdPracticePolicySnapshot(gdQuestionBankService.practiceSnapshot(quiz.getGdSourceBinding()));
        }
        List<Question> gdQuestions = null;
        if(GdQuestionBankService.isGd(quiz.getSubCategory())) {
            gdQuestions=questionRepository.findByQuiz_IdOrderByOrderIndexAsc(quiz.getId());
            initializeGdOptions(attempt,gdQuestions,true);
        }
        // Unlike GD, ASO has no per-attempt option shuffle to lock in at
        // creation time (persisted option order IS the display order,
        // always -- see AsoApprovedQuestionPool's own Javadoc on this) --
        // so there is no initializeAsoOptions(...,true) call here. A
        // presentation snapshot is only ever created lazily, the first time
        // a language switch is actually requested (see getAttemptState()),
        // which is also the only time re-fetching from source is needed.
        List<Question> asoQuestions = null;
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(quiz.getSubCategory())) {
            asoQuestions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(quiz.getId());
        }
        // The findResumableAttempt() check above is a plain read, not a lock --
        // it is NOT the concurrency guarantee. Two requests racing past it at
        // the same instant (double-click, retried network call) can both
        // reach this save(). The real guarantee is the DB-level partial unique
        // index on (quiz_id, user_details_id) WHERE status='IN_PROGRESS' (see
        // the 20261115 migration): at most one of two concurrent inserts for
        // the same quiz+user can ever succeed; the other throws
        // DataIntegrityViolationException, aborting THIS transaction, caught
        // by startAttempt()'s outer wrapper above which retries in a fresh
        // one (resumeAfterLostCreationRace()) rather than surfacing a raw
        // conflict to the client.
        attempt = attemptRepository.save(attempt);
        // Exposure is recorded here -- on an attempt actually being STARTED for
        // the first time, in the SAME transaction as the Attempt row itself
        // (this method is @Transactional) -- never at mere quiz generation
        // (nothing was shown yet) and never twice for a resumed attempt (the
        // early findResumableAttempt() return above never reaches this code a
        // second time; a lost creation race never reaches it at all, since
        // the save() above throws first). See QuestionExposure's own Javadoc.
        if(gdQuestions!=null)recordGdQuestionExposures(attempt,quiz,gdQuestions);
        if(asoQuestions!=null)recordAsoQuestionExposures(attempt,quiz,asoQuestions);

        // Funnel visibility (launch-readiness Priority 6) -- no PII, no
        // answer-key content, just enough to count starts and join against
        // the eventual MOCK_TEST_SUBMITTED line by attemptId.
        log.info("FUNNEL_EVENT event=MOCK_TEST_STARTED attemptId={} quizId={} userDetailsId={}",
                attempt.getId(), quiz.getId(), userDetails.getId());

        return buildAttemptStartResponse(attempt);
    }

    /**
     * Looks up this user's IN_PROGRESS attempt on this quiz, if any. If one
     * exists but its deadline has already passed (e.g. they lost power/
     * network and came back well after time was up), it's finalized here --
     * graded and marked EXPIRED -- and treated as not resumable, since
     * "spend the full time" should end the attempt, not silently keep it
     * open forever.
     */
    private Optional<Attempt> findResumableAttempt(Quiz quiz, UserDetails userDetails) {
        Optional<Attempt> inProgress = attemptRepository.findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(
                quiz.getId(), userDetails.getId(), QuizAttemptStatus.IN_PROGRESS.name());
        if (inProgress.isEmpty()) {
            return Optional.empty();
        }
        Attempt attempt = inProgress.get();
        if(GdQuestionBankService.isGd(quiz.getSubCategory())) {
            try { requireGdReady(quiz); } catch(AttemptExpiredException ex) {return Optional.empty();}
        }
        if(com.togsyn.tech.utility.AsoPaperPolicy.isAso(quiz.getSubCategory())) {
            try { requireAsoReady(quiz); } catch(AttemptExpiredException ex) {return Optional.empty();}
        }
        if (nowFor(attempt.getQuiz()).isAfter(effectiveDeadline(attempt))) {
            finalizeExpiredAttempt(attempt);
            return Optional.empty();
        }
        return Optional.of(attempt);
    }

    /** Grades and closes out an attempt whose time ran out while nobody was watching. */
    private void finalizeExpiredAttempt(Attempt attempt) {
        List<Question> allQuestions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());
        gradeAndFinalize(attempt, allQuestions, true);
    }

    /**
     * The real deadline, shifted forward by every second this attempt has
     * ever spent paused -- including a pause that's still open right now.
     * Because an open pause's elapsed time (now - pausedAt) is added back in
     * on every call, the gap between "now" and this deadline stays constant
     * for as long as the pause lasts, which is exactly what makes the
     * countdown appear frozen without the server needing a background job
     * or the client needing anything smarter than "stop ticking locally."
     * Resuming (see resumeAttempt()) folds that open-ended gap into
     * totalPausedSeconds and clears pausedAt, making the shift permanent.
     */
    private LocalDateTime effectiveDeadline(Attempt attempt) {
        int pausedSeconds = attempt.getTotalPausedSeconds() != null ? attempt.getTotalPausedSeconds() : 0;
        if (attempt.getPausedAt() != null) {
            pausedSeconds += (int) Duration.between(attempt.getPausedAt(), nowFor(attempt.getQuiz())).getSeconds();
        }
        return attempt.getStartedAt().plusSeconds(attempt.getQuiz().getDurationSeconds() + pausedSeconds);
    }

    @Transactional
    public AttemptStartResponseDTO pauseAttempt(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory()))
            throw new AttemptExpiredException("ASO paper clocks cannot be paused");
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is no longer in progress.");
        }
        if (nowFor(attempt.getQuiz()).isAfter(effectiveDeadline(attempt))) {
            finalizeExpiredAttempt(attempt);
            throw new AttemptExpiredException("This attempt's time ran out. Check your result instead.");
        }
        if (attempt.getPausedAt() == null) {
            attempt.setPausedAt(nowFor(attempt.getQuiz()));
            attemptRepository.save(attempt);
        }
        return buildAttemptStartResponse(attempt);
    }

    @Transactional
    public AttemptStartResponseDTO resumeAttempt(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory()))
            throw new AttemptExpiredException("ASO paper clocks cannot be paused");
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is no longer in progress.");
        }
        if (attempt.getPausedAt() != null) {
            int elapsed = (int) Duration.between(attempt.getPausedAt(), nowFor(attempt.getQuiz())).getSeconds();
            int priorPaused = attempt.getTotalPausedSeconds() != null ? attempt.getTotalPausedSeconds() : 0;
            attempt.setTotalPausedSeconds(priorPaused + elapsed);
            attempt.setPausedAt(null);
            attemptRepository.save(attempt);
        }
        return buildAttemptStartResponse(attempt);
    }

    private AttemptStartResponseDTO buildAttemptStartResponse(Attempt attempt) {
        List<Question> questions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());
        GdPresentation gd=gdPresentation(attempt,questions);
        AsoPresentation aso=asoPresentation(attempt,questions);
        Map<Long, Long> selectedByQuestionId = attemptAnswerRepository.findByAttempt_Id(attempt.getId()).stream()
                .filter(a -> a.getSelectedOption() != null)
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), a -> a.getSelectedOption().getId()));

        AttemptStartResponseDTO response = new AttemptStartResponseDTO();
        response.setAttemptId(attempt.getId());
        if(gd!=null){response.setExamId("AGNIVEER_GD");response.setLanguage(gd.language());}
        if(aso!=null){response.setLanguage(aso.language());}
        // This server always runs in UTC (see AttemptStartResponseDTO's
        // Javadoc) -- treating the naive LocalDateTime as UTC here is
        // correct, not an assumption, since that's the clock it came from.
        response.setStartedAt(attempt.getStartedAt().toInstant(ZoneOffset.UTC));
        response.setDeadline(effectiveDeadline(attempt).toInstant(ZoneOffset.UTC));
        response.setPaused(attempt.getPausedAt() != null);
        if(practice(attempt)) {response.setScoringMode(attempt.getScoringMode());response.setScoringPolicyId(attempt.getScoringPolicyId());response.setScoringPolicyVersion(attempt.getScoringPolicyVersion());response.setScoringDisclaimer(GdQuestionBankService.PRACTICE_LABEL);}
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory())) {
            var start=response.getStartedAt();
            response.setExamId("TGPSC_ASO");
            if (com.togsyn.tech.utility.AsoPaperPolicy.isSinglePaper(attempt.getQuiz().getDurationSeconds())) {
                // A single-paper quiz has exactly one paper's worth of
                // questions persisted to begin with -- there is no second
                // paper to transition into, so the whole attempt duration
                // belongs to whichever paper this quiz actually contains
                // (read from its own persisted questions, not assumed).
                String soloPaperId = questions.isEmpty() ? "PAPER_I" : questions.get(0).getSection();
                var deadline = start.plusSeconds(attempt.getQuiz().getDurationSeconds());
                response.setActivePaperId(soloPaperId);
                response.setPaperDeadline(deadline);
                response.setPaperWindows(List.of(new AttemptStartResponseDTO.PaperWindow(soloPaperId, start, deadline)));
            } else {
                var window=com.togsyn.tech.utility.AsoPaperPolicy.window(start,java.time.Instant.now());
                response.setActivePaperId(window.paperId());
                response.setPaperDeadline(window.deadline());
                response.setPaperWindows(List.of(
                    new AttemptStartResponseDTO.PaperWindow("PAPER_I",start,start.plusSeconds(9000)),
                    new AttemptStartResponseDTO.PaperWindow("PAPER_II",start.plusSeconds(9000),start.plusSeconds(18000))));
            }
        }
        response.setQuestions(questions.stream()
                .filter(q -> response.getActivePaperId() == null || response.getActivePaperId().equals(q.getSection()))
                .map(q -> toQuestionForAttemptDTO(q, selectedByQuestionId.get(q.getId()),gd,aso))
                .collect(Collectors.toList()));
        return response;
    }

    private QuestionForAttemptDTO toQuestionForAttemptDTO(Question question, Long selectedOptionId,GdPresentation gd,AsoPresentation aso) {
        QuestionForAttemptDTO dto = new QuestionForAttemptDTO();
        dto.setId(question.getId());
        dto.setSection(question.getSection());
        dto.setPrompt(gd!=null?gd.items().get(question.getId()).prompt():aso!=null?aso.items().get(question.getId()).prompt():question.getPrompt());
        dto.setOrderIndex(question.getOrderIndex());
        dto.setSelectedOptionId(selectedOptionId);
        List<QuestionOption> displayOptions = gd!=null?gdOptions(question,gd):aso!=null?asoOptions(question,aso):question.getOptions();
        dto.setOptions(displayOptions.stream().map(opt -> {
            QuestionOptionDTO optDto = new QuestionOptionDTO();
            optDto.setId(opt.getId());
            optDto.setText(gd!=null?gdText(question,opt,gd):aso!=null?asoText(question,opt,aso):opt.getText());
            return optDto;
            // Deliberately never sets isCorrect here -- see QuestionOptionDTO.
        }).collect(Collectors.toList()));
        return dto;
    }

    @Transactional
    public void submitAnswer(Long attemptId, String callerUserId, SubmitAnswerRequestDTO request) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is finalized and cannot be changed.");
        }
        if (attempt.getPausedAt() != null) {
            // Belt and braces -- the frontend hides the question UI while
            // paused, but a stale tab/multi-tab could still fire this.
            throw new AttemptExpiredException("This attempt is paused. Resume it before answering.");
        }
        if (nowFor(attempt.getQuiz()).isAfter(effectiveDeadline(attempt))) {
            throw new AttemptExpiredException("This attempt's time limit has passed. Submit to see your result.");
        }

        Question question = questionRepository.findById(request.getQuestionId())
                .orElseThrow(() -> new QuizNotFoundException("Question not found: " + request.getQuestionId()));
        if (question.getQuiz() == null || !attempt.getQuiz().getId().equals(question.getQuiz().getId())) {
            throw new QuizNotFoundException("Question does not belong to this attempt's quiz");
        }

        // Cross-paper window enforcement only means anything for the combined
        // (both-papers-in-one-quiz) shape -- a single-paper quiz has only one
        // paper's questions to begin with (question.getQuiz() was just
        // confirmed to match above), so there is no other window to stray
        // into; the generic deadline check above already covers it.
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory())
                && !com.togsyn.tech.utility.AsoPaperPolicy.isSinglePaper(attempt.getQuiz().getDurationSeconds())
                && !com.togsyn.tech.utility.AsoPaperPolicy.answerAllowed(question.getSection(),
                    attempt.getStartedAt().toInstant(ZoneOffset.UTC),java.time.Instant.now()))
            throw new AttemptExpiredException("Question is outside the current ASO paper window");

        AttemptAnswer answer = attemptAnswerRepository
                .findByAttempt_IdAndQuestion_Id(attemptId, request.getQuestionId())
                .orElseGet(() -> {
                    AttemptAnswer newAnswer = new AttemptAnswer();
                    newAnswer.setAttempt(attempt);
                    newAnswer.setQuestion(question);
                    return newAnswer;
                });

        if (request.getSelectedOptionId() == null) {
            answer.setSelectedOption(null);
        } else {
            QuestionOption selected = question.getOptions().stream()
                    .filter(o -> o.getId().equals(request.getSelectedOptionId()))
                    .findFirst()
                    .orElseThrow(() -> new QuizNotFoundException("Option not found for this question"));
            answer.setSelectedOption(selected);
        }
        // isCorrect is intentionally left unset until submitAttempt() grades
        // the whole thing at once -- no point scoring answer-by-answer when
        // a candidate can still change their mind before final submit.
        attemptAnswerRepository.save(answer);
    }

    @Transactional
    public AttemptResultDTO submitAttempt(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (QuizAttemptStatus.SUBMITTED.name().equals(attempt.getStatus())
                || QuizAttemptStatus.EXPIRED.name().equals(attempt.getStatus())) {
            // Idempotent final submission returns the existing review; never regrades.
            return getAttemptResult(attemptId, callerUserId);
        }
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is not open for submission.");
        }
        // The "wait for Paper II" gate only makes sense for the combined
        // (both-papers-in-one-quiz) shape -- a single-paper quiz is its own
        // complete, standalone test and can be submitted as soon as the
        // candidate is ready, exactly like every other exam type.
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory())
                && !com.togsyn.tech.utility.AsoPaperPolicy.isSinglePaper(attempt.getQuiz().getDurationSeconds())
                && java.time.Instant.now().isBefore(attempt.getStartedAt().toInstant(ZoneOffset.UTC).plusSeconds(9000)))
            throw new AttemptExpiredException("ASO final submission is available in Paper II; Paper I advances automatically");
        boolean late = nowFor(attempt.getQuiz()).isAfter(effectiveDeadline(attempt));

        List<Question> allQuestions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());
        gradeAndFinalize(attempt, allQuestions, late);

        return buildResult(attempt, allQuestions, attemptAnswerRepository.findByAttempt_Id(attemptId));
    }

    /** Shared by an explicit Submit click and by auto-finalizing an attempt whose time ran out unattended. */
    private void gradeAndFinalize(Attempt attempt, List<Question> allQuestions, boolean late) {
        List<AttemptAnswer> existingAnswers = attemptAnswerRepository.findByAttempt_Id(attempt.getId());
        Map<Long, AttemptAnswer> answersByQuestionId = existingAnswers.stream()
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), a -> a));

        // A running double, not an int: a question's negativeMarkingFraction
        // (e.g. 1d/3) makes the per-question deduction fractional even
        // though points themselves are whole numbers. Only the FINAL total
        // is rounded back to the Integer Attempt.score column expects --
        // keeping that column's type unchanged avoids a wider migration
        // (DTOs, frontend result display, certificate eligibility checks)
        // for a feature that only needs the net total to end up correct.
        double totalScore = 0;
        for (Question question : allQuestions) {
            AttemptAnswer answer = answersByQuestionId.get(question.getId());
            int points = question.getPoints() != null ? question.getPoints() : 1;
            if (answer == null) {
                // Unanswered -- no negative marking on an unanswered
                // question on any real exam this catalog models (every
                // sourced "-X per wrong answer" pattern is phrased as
                // "wrong", never "unattempted") -- simply nothing to grade.
                // Not creating a row keeps the answer sheet's "unanswered"
                // state unambiguous (no selectedOption at all).
                continue;
            }
            boolean correct = answer.getSelectedOption() != null && answer.getSelectedOption().isCorrect();
            answer.setIsCorrect(correct);
            attemptAnswerRepository.save(answer);
            if (correct) {
                totalScore += points;
            } else if (answer.getSelectedOption() != null && question.getNegativeMarkingFraction() != null) {
                totalScore -= points * question.getNegativeMarkingFraction();
            }
        }

        if(practice(attempt)) {
            gdQuestionBankService.requirePracticeBinding(attempt.getGdPracticePolicySnapshot(),attempt.getQuiz().getGdSourceBinding());
            if(allQuestions.size()!=50 || allQuestions.stream().anyMatch(q->!Integer.valueOf(1).equals(q.getPoints())||!Double.valueOf(0).equals(q.getNegativeMarkingFraction())))throw new AttemptExpiredException("Practice policy/structure changed");
        }
        attempt.setSubmittedAt(nowFor(attempt.getQuiz()));
        attempt.setScore((int) Math.round(totalScore));
        attempt.setStatus(late ? QuizAttemptStatus.EXPIRED.name() : QuizAttemptStatus.SUBMITTED.name());
        if(practice(attempt)) {
            try {attempt.setGdPracticeResultSnapshot(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(buildResult(attempt,allQuestions,existingAnswers)));}
            catch(java.io.IOException ex){throw new AttemptExpiredException("Could not persist practice result snapshot");}
        }
        attemptRepository.save(attempt);

        // Funnel visibility (launch-readiness Priority 6) -- score only,
        // never the answer key or which questions were right/wrong.
        log.info("FUNNEL_EVENT event=MOCK_TEST_SUBMITTED attemptId={} quizId={} userDetailsId={} status={} score={} late={}",
                attempt.getId(), attempt.getQuiz().getId(), attempt.getUserDetails().getId(),
                attempt.getStatus(), attempt.getScore(), late);

        // No-op for anything that isn't a passing CERTIFICATION attempt --
        // see CertificateService.issueIfEligible. A late/expired submit can
        // still earn a certificate (passing the content is what matters,
        // not whether Submit was clicked before the clock ran out) --
        // same no-negative-marking philosophy as the score itself.
        certificateService.issueIfEligible(attempt, attempt.getQuiz().getCategory(),
                attempt.getQuiz().getSubCategory(), allQuestions.size());
    }

    /**
     * Reloads an in-progress attempt's current state (questions + prior
     * selections) without creating or mutating anything on the happy path --
     * used when the attempt page itself is reloaded directly (e.g. after a
     * network drop) rather than navigated to via the quiz list.
     */
    @Transactional
    public AttemptStartResponseDTO getAttemptState(Long attemptId, String callerUserId) {
        return getAttemptState(attemptId,callerUserId,null);
    }
    @Transactional
    public AttemptStartResponseDTO getAttemptState(Long attemptId,String callerUserId,String language) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is no longer in progress. Check your result instead.");
        }
        if (nowFor(attempt.getQuiz()).isAfter(effectiveDeadline(attempt))) {
            finalizeExpiredAttempt(attempt);
            throw new AttemptExpiredException("This attempt's time ran out. Check your result instead.");
        }
        if(GdQuestionBankService.isGd(attempt.getQuiz().getSubCategory())&&language!=null) {
            var qs=questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());initializeGdOptions(attempt,qs,false);
            try{attempt.setGdOptionOrderSnapshot(com.togsyn.tech.utility.GdAttemptOptions.withLanguage(attempt.getGdOptionOrderSnapshot(),gdCanonical(qs),attempt.getQuiz().getGdSourceBinding(),language));}
            catch(IllegalStateException ex){throw new IllegalArgumentException("GD supports ENGLISH, TELUGU or HINDI only");}
            attemptRepository.save(attempt);
        }
        if(com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory())&&language!=null) {
            var qs=questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());initializeAsoOptions(attempt,qs,false);
            try{attempt.setAsoOptionOrderSnapshot(com.togsyn.tech.utility.AsoAttemptOptions.withLanguage(attempt.getAsoOptionOrderSnapshot(),asoCanonical(qs),bindingOrStaticPlaceholder(attempt.getQuiz()),language));}
            catch(IllegalStateException ex){throw new IllegalArgumentException("ASO supports ENGLISH or TELUGU only");}
            attemptRepository.save(attempt);
        }
        return buildAttemptStartResponse(attempt);
    }

    @Transactional
    public AttemptResultDTO getAttemptResult(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (!QuizAttemptStatus.SUBMITTED.name().equals(attempt.getStatus())
                && !QuizAttemptStatus.EXPIRED.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is not finalized for review.");
        }
        if(practice(attempt))return storedPracticeResult(attempt,true);
        List<Question> allQuestions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());
        List<AttemptAnswer> answers = attemptAnswerRepository.findByAttempt_Id(attemptId);
        return buildResult(attempt, allQuestions, answers);
    }

    private AttemptResultDTO buildResult(Attempt attempt, List<Question> allQuestions, List<AttemptAnswer> answers) {
        GdPresentation gd=gdPresentation(attempt,allQuestions);
        AsoPresentation aso=asoPresentation(attempt,allQuestions);
        Map<Long, AttemptAnswer> answersByQuestionId = answers.stream()
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), a -> a));

        Map<String, int[]> sectionTally = new LinkedHashMap<>(); // [correct, total]
        List<AnswerReviewDTO> reviews = new ArrayList<>();

        for (Question question : allQuestions) {
            String section = question.getSection();
            sectionTally.putIfAbsent(section, new int[2]);
            sectionTally.get(section)[1]++;

            AttemptAnswer answer = answersByQuestionId.get(question.getId());
            QuestionOption correctOption = question.getOptions().stream()
                    .filter(QuestionOption::isCorrect)
                    .findFirst()
                    .orElse(null);

            AnswerReviewDTO review = new AnswerReviewDTO();
            review.setQuestionId(question.getId());
            review.setSection(section);
            review.setPrompt(gd!=null?gd.items().get(question.getId()).prompt():aso!=null?aso.items().get(question.getId()).prompt():question.getPrompt());
            review.setExplanation(gd!=null?gd.items().get(question.getId()).explanation():aso!=null?aso.items().get(question.getId()).explanation():question.getExplanation());
            List<QuestionOption> displayOptions = gd!=null?gdOptions(question,gd):aso!=null?asoOptions(question,aso):question.getOptions();
            review.setOptions(displayOptions.stream().map(opt -> {
                AnswerOptionReviewDTO optDto = new AnswerOptionReviewDTO();
                optDto.setId(opt.getId());
                optDto.setText(gd!=null?gdText(question,opt,gd):aso!=null?asoText(question,opt,aso):opt.getText());
                optDto.setCorrect(opt.isCorrect());
                return optDto;
            }).collect(Collectors.toList()));
            if (correctOption != null) {
                review.setCorrectOptionId(correctOption.getId());
                review.setCorrectOptionText(gd!=null?gdText(question,correctOption,gd):aso!=null?asoText(question,correctOption,aso):correctOption.getText());
            }
            if (answer != null && answer.getSelectedOption() != null) {
                review.setSelectedOptionId(answer.getSelectedOption().getId());
                review.setSelectedOptionText(gd!=null?gdText(question,answer.getSelectedOption(),gd):aso!=null?asoText(question,answer.getSelectedOption(),aso):answer.getSelectedOption().getText());
                review.setCorrect(Boolean.TRUE.equals(answer.getIsCorrect()));
                if (review.isCorrect()) {
                    sectionTally.get(section)[0]++;
                }
            }
            reviews.add(review);
        }

        List<SectionScoreDTO> sectionScores = sectionTally.entrySet().stream().map(e -> {
            SectionScoreDTO dto = new SectionScoreDTO();
            dto.setSection(e.getKey());
            dto.setCorrect(e.getValue()[0]);
            dto.setTotal(e.getValue()[1]);
            return dto;
        }).collect(Collectors.toList());

        AttemptResultDTO result = new AttemptResultDTO();
        result.setAttemptId(attempt.getId());
        result.setTotalScore(attempt.getScore() != null ? attempt.getScore() : 0);
        result.setTotalQuestions(allQuestions.size());
        result.setSectionScores(sectionScores);
        result.setAnswers(reviews);
        if(practice(attempt)) {
            result.setScoringMode(attempt.getScoringMode());result.setScoringPolicyId(attempt.getScoringPolicyId());result.setScoringPolicyVersion(attempt.getScoringPolicyVersion());result.setScoringDisclaimer(GdQuestionBankService.PRACTICE_LABEL);
            int correct=(int)reviews.stream().filter(AnswerReviewDTO::isCorrect).count();int unanswered=(int)reviews.stream().filter(r->r.getSelectedOptionId()==null).count();
            result.setCorrectCount(correct);result.setUnansweredCount(unanswered);result.setIncorrectCount(50-correct-unanswered);result.setMaximumScore(50);result.setPercentage(result.getTotalScore()*2.0);
            for(var section:sectionScores) {int empty=(int)reviews.stream().filter(r->Objects.equals(r.getSection(),section.getSection())&&r.getSelectedOptionId()==null).count();section.setUnanswered(empty);section.setIncorrect(section.getTotal()-section.getCorrect()-empty);}
        }
        return result;
    }

    private Attempt loadOwnedAttempt(Long attemptId, String callerUserId) {
        Attempt attempt = attemptRepository.findLockedById(attemptId)
                .orElseThrow(() -> new AttemptNotFoundException("Attempt not found: " + attemptId));
        requireAsoEnabled(attempt.getQuiz());
        if (!attempt.getUserDetails().getUserId().equals(callerUserId)) {
            throw new UnauthorizedAccessException("This attempt does not belong to the caller");
        }
        if(practice(attempt)&&(QuizAttemptStatus.SUBMITTED.name().equals(attempt.getStatus())||QuizAttemptStatus.EXPIRED.name().equals(attempt.getStatus()))) {
            try{gdQuestionBankService.requirePracticeHistory(attempt.getGdPracticePolicySnapshot());}catch(IllegalStateException ex){throw new AttemptExpiredException("Practice history access disabled");}
            return attempt;
        }
        requireGdReady(attempt.getQuiz());
        requireAsoReady(attempt.getQuiz());
        if(practice(attempt)) {
            gdQuestionBankService.requirePracticeBinding(attempt.getGdPracticePolicySnapshot(),attempt.getQuiz().getGdSourceBinding());
        }
        return attempt;
    }

    /** Writes one QuestionExposure row per question that carries a real
     * sourceQuestionId -- questions generated before that field existed, or
     * by any path that never populates it, are silently skipped (not an
     * error; they simply cannot participate in exposure tracking). No-op if
     * questionExposureRepository isn't wired (feature not yet deployed
     * everywhere) or the binding can't be parsed -- exposure recording must
     * never be able to fail attempt creation itself; "did we successfully
     * start the attempt" and "did we successfully record its exposure" are
     * different concerns, and this method's own failure mode is to do
     * nothing, not to throw. */
    private void recordGdQuestionExposures(Attempt attempt, Quiz quiz, List<Question> gdQuestions) {
        if (questionExposureRepository == null) return;
        String approvedBankVersionId;
        try {
            approvedBankVersionId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(quiz.getGdSourceBinding()).path("bankSha256").asText();
        } catch (Exception ex) {
            log.warn("Could not parse GD source binding for exposure recording. quizId:{}", quiz.getId());
            return;
        }
        for (Question q : gdQuestions) {
            if (q.getSourceQuestionId() == null) continue;
            var exposure = new com.togsyn.tech.entity.QuestionExposure();
            exposure.setUserDetailsId(attempt.getUserDetails().getId());
            exposure.setExamCategory(quiz.getSubCategory());
            exposure.setQuestionId(q.getSourceQuestionId());
            exposure.setApprovedBankVersionId(approvedBankVersionId);
            exposure.setTier(quiz.getGenerationTier());
            exposure.setQuizId(quiz.getId());
            exposure.setAttemptId(attempt.getId());
            exposure.setExposedAt(nowFor(quiz));
            questionExposureRepository.save(exposure);
        }
    }
    /** ASO equivalent of recordGdQuestionExposures() -- only ever called with
     * asoQuestions when the quiz has a dynamic asoSourceBinding (see the
     * startAttemptInTransaction() call site); the existing static select()
     * path records no exposure, exactly as before this change. */
    private void recordAsoQuestionExposures(Attempt attempt, Quiz quiz, List<Question> asoQuestions) {
        if (questionExposureRepository == null) return;
        if (quiz.getAsoSourceBinding() == null) return;
        String approvedBankVersionId;
        try {
            approvedBankVersionId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(quiz.getAsoSourceBinding()).path("approvedBankVersionId").asText();
        } catch (Exception ex) {
            log.warn("Could not parse ASO source binding for exposure recording. quizId:{}", quiz.getId());
            return;
        }
        for (Question q : asoQuestions) {
            if (q.getSourceQuestionId() == null) continue;
            var exposure = new com.togsyn.tech.entity.QuestionExposure();
            exposure.setUserDetailsId(attempt.getUserDetails().getId());
            exposure.setExamCategory(quiz.getSubCategory());
            exposure.setQuestionId(q.getSourceQuestionId());
            exposure.setApprovedBankVersionId(approvedBankVersionId);
            exposure.setTier(quiz.getGenerationTier());
            exposure.setQuizId(quiz.getId());
            exposure.setAttemptId(attempt.getId());
            exposure.setExposedAt(nowFor(quiz));
            questionExposureRepository.save(exposure);
        }
    }

    private record AsoLocalized(String prompt,String explanation,Map<Long,String> text) {}
    private record AsoPresentation(String language,Map<Long,List<Long>> orders,Map<Long,AsoLocalized> items) {}
    private Map<Long,List<Long>> asoCanonical(List<Question> qs) {
        Map<Long,List<Long>> result=new LinkedHashMap<>();for(var q:qs)result.put(q.getId(),q.getOptions().stream().map(QuestionOption::getId).toList());return result;
    }
    /** ASO equivalent of initializeGdOptions() -- same role, same matching-
     * by-text approach to figure out which persisted DB option row
     * corresponds to which stable "A"/"B"/"C"/"D" source identity (neither
     * QuestionOption nor the existing static select() path has ever stored
     * that identity directly). newAttempt=true only from
     * startAttemptInTransaction(); every later call (resume, language
     * switch, result view) passes false and reuses whatever snapshot
     * already exists. A no-op for any non-ASO quiz. */
    private void initializeAsoOptions(Attempt attempt,List<Question> qs,boolean newAttempt) {
        if(!com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory()))return;
        try {
            var canonical=asoCanonical(qs);String binding=attempt.getQuiz().getAsoSourceBinding();
            if(attempt.getAsoOptionOrderSnapshot()!=null){com.togsyn.tech.utility.AsoAttemptOptions.read(attempt.getAsoOptionOrderSnapshot(),canonical,bindingOrStaticPlaceholder(attempt.getQuiz()));return;}
            String effectiveBinding=bindingOrStaticPlaceholder(attempt.getQuiz());
            String language;
            List<AsoQuestionBankService.Item> source;
            if (binding != null) {
                language = new com.fasterxml.jackson.databind.ObjectMapper().readTree(binding).path("language").asText();
                source = asoQuestionBankService.resolveDynamicBinding(binding, language);
            } else {
                // Static path: deterministic by quizId+tier, re-callable for
                // any language without a stored binding -- the generation
                // language is whatever the Quiz's own language field says.
                language = attempt.getQuiz().getLanguage();
                source = asoQuestionBankService.select(attempt.getQuiz().getGenerationTier(), language, attempt.getQuiz().getId().toString());
            }
            var orders=new LinkedHashMap<Long,List<Long>>();
            for(int i=0;i<qs.size();i++) {
                var q=qs.get(i);var item=source.get(i);List<Long> ids=new ArrayList<>();
                if(newAttempt)for(var option:item.options())ids.add(q.getOptions().stream().filter(o->o.getText().equals(option.text())).findFirst().orElseThrow().getId());
                else ids.addAll(canonical.get(q.getId())); // Legacy attempts keep the order already presented.
                orders.put(q.getId(),List.copyOf(ids));
            }
            attempt.setAsoOptionOrderSnapshot(com.togsyn.tech.utility.AsoAttemptOptions.create(orders,effectiveBinding,language));
            if(attempt.getId()!=null)attemptRepository.save(attempt);
        }catch(Exception ex){throw new AttemptExpiredException("ASO option order unavailable; attempt cannot be safely presented");}
    }
    /** AsoAttemptOptions hashes "binding" as its own tamper-detection anchor
     * -- the static path has no real binding string to hash, so a stable,
     * quiz-identity-derived placeholder stands in (never used for content
     * lookup, only for snapshot identity continuity across calls on the
     * SAME quiz). */
    private String bindingOrStaticPlaceholder(Quiz quiz) {
        return quiz.getAsoSourceBinding() != null ? quiz.getAsoSourceBinding() : "STATIC-ASO-" + quiz.getId();
    }
    private AsoPresentation asoPresentation(Attempt attempt,List<Question> qs) {
        if(!com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory()))return null;
        // No snapshot means no language switch has ever been requested on
        // this attempt -- the persisted rows already ARE the correct
        // display state (no shuffle to replay, unlike GD), so there is
        // nothing to recompute and no reason to touch asoQuestionBankService
        // at all. Only getAttemptState()'s explicit-language branch ever
        // creates the first snapshot.
        if(attempt.getAsoOptionOrderSnapshot()==null)return null;
        try {
            String effectiveBinding=bindingOrStaticPlaceholder(attempt.getQuiz());
            var state=com.togsyn.tech.utility.AsoAttemptOptions.read(attempt.getAsoOptionOrderSnapshot(),asoCanonical(qs),effectiveBinding);
            String asoBinding=attempt.getQuiz().getAsoSourceBinding();
            List<AsoQuestionBankService.Item> original, translated;
            if (asoBinding != null) {
                String generationLanguage = new com.fasterxml.jackson.databind.ObjectMapper().readTree(asoBinding).path("language").asText();
                original = asoQuestionBankService.resolveDynamicBinding(asoBinding, generationLanguage);
                translated = asoQuestionBankService.resolveDynamicBinding(asoBinding, state.language());
            } else {
                String tier = attempt.getQuiz().getGenerationTier(), identity = attempt.getQuiz().getId().toString();
                original = asoQuestionBankService.select(tier, attempt.getQuiz().getLanguage(), identity);
                translated = asoQuestionBankService.select(tier, state.language(), identity);
            }
            Map<Long,AsoLocalized> items=new LinkedHashMap<>();
            for(int i=0;i<qs.size();i++) {
                var q=qs.get(i);var from=original.get(i);var to=translated.get(i);Map<Long,String> text=new HashMap<>();
                for(var option:from.options()) {
                    var id=q.getOptions().stream().filter(o->o.getText().equals(option.text())).findFirst().orElseThrow().getId();
                    text.put(id,to.options().stream().filter(o->o.id().equals(option.id())).findFirst().orElseThrow().text());
                }
                items.put(q.getId(),new AsoLocalized(to.prompt(),to.explanation(),Map.copyOf(text)));
            }
            return new AsoPresentation(state.language(),state.orders(),Map.copyOf(items));
        }catch(Exception ex){throw new AttemptExpiredException("ASO presentation unavailable: source or option identity changed");}
    }
    private List<QuestionOption> asoOptions(Question q,AsoPresentation aso) {
        if(aso==null)return q.getOptions();Map<Long,QuestionOption> byId=new HashMap<>();q.getOptions().forEach(o->byId.put(o.getId(),o));
        return aso.orders().get(q.getId()).stream().map(byId::get).toList();
    }
    private String asoText(Question q,QuestionOption option,AsoPresentation aso){return aso==null?option.getText():aso.items().get(q.getId()).text().get(option.getId());}

    private record GdLocalized(String prompt,String explanation,Map<Long,String> text) {}
    private record GdPresentation(String language,Map<Long,List<Long>> orders,Map<Long,GdLocalized> items) {}
    private Map<Long,List<Long>> gdCanonical(List<Question> qs) {
        Map<Long,List<Long>> result=new LinkedHashMap<>();for(var q:qs)result.put(q.getId(),q.getOptions().stream().map(QuestionOption::getId).toList());return result;
    }
    private void initializeGdOptions(Attempt attempt,List<Question> qs,boolean newAttempt) {
        if(!GdQuestionBankService.isGd(attempt.getQuiz().getSubCategory()))return;
        try {
            var canonical=gdCanonical(qs);String binding=attempt.getQuiz().getGdSourceBinding();
            if(attempt.getGdOptionOrderSnapshot()!=null){com.togsyn.tech.utility.GdAttemptOptions.read(attempt.getGdOptionOrderSnapshot(),canonical,binding);return;}
            var source=GdQuestionBankService.isDynamicBinding(binding)
                ? gdQuestionBankService.resolveDynamicBinding(binding,newAttempt)
                : (newAttempt?gdQuestionBankService.prepareForNewAttempt(binding):gdQuestionBankService.selectBound(binding));
            var orders=new LinkedHashMap<Long,List<Long>>();
            for(int i=0;i<qs.size();i++) {
                var q=qs.get(i);var item=source.items().get(i);List<Long> ids=new ArrayList<>();
                if(newAttempt)for(var option:item.options())ids.add(q.getOptions().stream().filter(o->o.getText().equals(option.text())).findFirst().orElseThrow().getId());
                else ids.addAll(canonical.get(q.getId())); // Legacy attempts keep the order already presented.
                orders.put(q.getId(),List.copyOf(ids));
            }
            String language=new com.fasterxml.jackson.databind.ObjectMapper().readTree(binding).path("language").asText();
            attempt.setGdOptionOrderSnapshot(com.togsyn.tech.utility.GdAttemptOptions.create(orders,binding,language));
            if(attempt.getId()!=null)attemptRepository.save(attempt);
        }catch(Exception ex){throw new AttemptExpiredException("GD option order unavailable; attempt cannot be safely presented");}
    }
    private GdPresentation gdPresentation(Attempt attempt,List<Question> qs) {
        if(!GdQuestionBankService.isGd(attempt.getQuiz().getSubCategory()))return null;
        initializeGdOptions(attempt,qs,false);
        try {
            var state=com.togsyn.tech.utility.GdAttemptOptions.read(attempt.getGdOptionOrderSnapshot(),gdCanonical(qs),attempt.getQuiz().getGdSourceBinding());
            String gdBinding=attempt.getQuiz().getGdSourceBinding();
            boolean isDynamic=GdQuestionBankService.isDynamicBinding(gdBinding);
            var original=isDynamic?gdQuestionBankService.resolveDynamicBinding(gdBinding,false):gdQuestionBankService.selectBound(gdBinding);
            var translated=isDynamic?gdQuestionBankService.resolveDynamicBinding(gdBinding,state.language(),false):gdQuestionBankService.inLanguage(gdBinding,state.language());
            Map<Long,GdLocalized> items=new LinkedHashMap<>();
            for(int i=0;i<qs.size();i++) {
                var q=qs.get(i);var from=original.items().get(i);var to=translated.items().get(i);Map<Long,String> text=new HashMap<>();
                for(var option:from.options()) {
                    var id=q.getOptions().stream().filter(o->o.getText().equals(option.text())).findFirst().orElseThrow().getId();
                    text.put(id,to.options().stream().filter(o->o.id().equals(option.id())).findFirst().orElseThrow().text());
                }
                items.put(q.getId(),new GdLocalized(to.prompt(),to.explanation(),Map.copyOf(text)));
            }
            return new GdPresentation(state.language(),state.orders(),Map.copyOf(items));
        }catch(Exception ex){throw new AttemptExpiredException("GD presentation unavailable: source or option identity changed");}
    }
    private List<QuestionOption> gdOptions(Question q,GdPresentation gd) {
        if(gd==null)return q.getOptions();Map<Long,QuestionOption> byId=new HashMap<>();q.getOptions().forEach(o->byId.put(o.getId(),o));
        return gd.orders().get(q.getId()).stream().map(byId::get).toList();
    }
    private String gdText(Question q,QuestionOption option,GdPresentation gd){return gd==null?option.getText():gd.items().get(q.getId()).text().get(option.getId());}

    private boolean practice(Attempt a) {return GdQuestionBankService.isGd(a.getQuiz().getSubCategory())&&GdQuestionBankService.PRACTICE_MODE.equals(a.getScoringMode());}
    private AttemptResultDTO storedPracticeResult(Attempt a,boolean requireAccess) {
        try {
            if(requireAccess)gdQuestionBankService.requirePracticeHistory(a.getGdPracticePolicySnapshot());else gdQuestionBankService.requirePracticeSnapshot(a.getGdPracticePolicySnapshot());
            if(!GdQuestionBankService.PRACTICE_ID.equals(a.getScoringPolicyId())||!GdQuestionBankService.PRACTICE_VERSION.equals(a.getScoringPolicyVersion()))throw new IllegalStateException("Unknown historical policy");
            var r=new com.fasterxml.jackson.databind.ObjectMapper().readValue(a.getGdPracticeResultSnapshot(),AttemptResultDTO.class);
            if(!Objects.equals(r.getAttemptId(),a.getId())||r.getTotalScore()!=a.getScore()||!GdQuestionBankService.PRACTICE_LABEL.equals(r.getScoringDisclaimer())||!GdQuestionBankService.PRACTICE_MODE.equals(r.getScoringMode())||!GdQuestionBankService.PRACTICE_ID.equals(r.getScoringPolicyId())||!GdQuestionBankService.PRACTICE_VERSION.equals(r.getScoringPolicyVersion()))throw new IllegalStateException("Practice result snapshot mismatch");
            return r;
        }catch(Exception ex){throw new AttemptExpiredException("Practice result snapshot unavailable");}
    }
}
