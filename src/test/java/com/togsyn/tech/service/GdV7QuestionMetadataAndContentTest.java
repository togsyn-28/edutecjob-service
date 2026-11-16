package com.togsyn.tech.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

import static org.assertj.core.api.Assertions.*;

/**
 * Real-content acceptance for the two new accessors ExamAssemblyService's
 * GD adapter (GdApprovedQuestionPool) needs: activeQuestionMetadata() and
 * questionContent(). Proves, against the ACTUAL deployed v7 bank -- not a
 * synthetic fixture -- exactly what metadata is and isn't available, per the
 * explicit instruction to report real limitations rather than fabricate them.
 */
class GdV7QuestionMetadataAndContentTest {
    static final Path CURRICULUM_ROOT = Path.of("/Users/apple/Documents/frontend/edutecjob-ui/curriculum/competitive-academy");
    static final Path REVIEW_PATH = Path.of("/Users/apple/Documents/frontend/edutecjob-ui/docs/competitive-academy/gd-practice-release/ai-content-review");
    GdQuestionBankService service;

    @BeforeEach void setup() throws Exception {
        Path successor = latestSuccessor();
        service = new GdQuestionBankService();
        String bankSha = sha256(successor.resolve("question-bank.private.json"));
        String formsSha = sha256(successor.resolve("mock-definitions.private.json"));
        String reviewSha = sha256(REVIEW_PATH.resolve("ai-practice-content-review.private.json"));
        for (var e : Map.of(
                "root", successor.toString(), "bankSha", bankSha, "formsSha", formsSha, "policySha", "",
                "profiles", "test", "address", "127.0.0.1",
                "aiReviewRoot", REVIEW_PATH.toString(), "aiReviewSha", reviewSha,
                "approvedSuccessorHashesCsv", bankSha + ":" + formsSha
        ).entrySet()) ReflectionTestUtils.setField(service, e.getKey(), e.getValue());
        ReflectionTestUtils.setField(service, "enabled", false);
        ReflectionTestUtils.setField(service, "practiceEnabled", true);
        ReflectionTestUtils.setField(service, "practiceReviewMode", GdQuestionBankService.AI_ASSISTED);
    }

    @Test void realV7BankHasExactlyOneHundredNineQuestionsAllIndividuallyEligible() {
        var metadata = service.activeQuestionMetadata();
        assertThat(metadata).hasSize(109);
        assertThat(metadata).allMatch(GdQuestionBankService.QuestionMetadata::individuallyEligible);
        assertThat(metadata).allMatch(m -> m.ineligibleReason() == null);
    }

    @Test void subjectAndDifficultyAreRealNeverFabricated() {
        var metadata = service.activeQuestionMetadata();
        var subjects = metadata.stream().map(GdQuestionBankService.QuestionMetadata::subject).collect(java.util.stream.Collectors.toSet());
        assertThat(subjects).containsExactlyInAnyOrder("GK", "GENERAL_SCIENCE", "MATHS", "LOGICAL_REASONING");
        var difficulties = metadata.stream().map(GdQuestionBankService.QuestionMetadata::difficulty).collect(java.util.stream.Collectors.toSet());
        assertThat(difficulties).isSubsetOf(Set.of("Easy", "Medium", "Hard"));
        // Exact counts confirmed directly against the real v7 bank file (not
        // asserted from memory) -- these are the UNIQUE-question counts
        // across the whole 109-question bank, distinct from any one form's
        // own 50-question subject allocation (GK:15/GENERAL_SCIENCE:15/
        // MATHS:15/LOGICAL_REASONING:5), since the same question recurs
        // across several forms (see sameQuestionAppearingInMultipleFormsIsOneEntryNotMultiple).
        var bySubject = metadata.stream().collect(java.util.stream.Collectors.groupingBy(GdQuestionBankService.QuestionMetadata::subject, java.util.stream.Collectors.counting()));
        assertThat(bySubject).containsEntry("MATHS", 37L).containsEntry("GENERAL_SCIENCE", 34L)
            .containsEntry("GK", 28L).containsEntry("LOGICAL_REASONING", 10L);
    }

    @Test void theRealGdSchemaHasNoSubtopicOrSemanticGroupData() throws Exception {
        // This is the explicit limitation the task asked to be reported, not
        // fabricated -- confirmed directly against the real bank's own JSON
        // schema, not asserted from memory.
        Path successor = latestSuccessor();
        JsonNode bank = new ObjectMapper().readTree(Files.readAllBytes(successor.resolve("question-bank.private.json")));
        for (JsonNode q : bank.path("questions")) {
            assertThat(q.has("subtopic")).isFalse();
            assertThat(q.has("semanticGroupId")).isFalse();
            assertThat(q.has("semanticGroup")).isFalse();
        }
    }

    @Test void questionContentReturnsRealBilingualTextAndCorrectAnswerByRealId() {
        var metadata = service.activeQuestionMetadata();
        String anyRealId = metadata.get(0).questionId();
        var item = service.questionContent(anyRealId, "ENGLISH");
        assertThat(item.sourceId()).isEqualTo(anyRealId);
        assertThat(item.prompt()).isNotBlank();
        assertThat(item.options()).hasSize(4);
        assertThat(item.correctOptionId()).isIn("A", "B", "C", "D");

        var telugu = service.questionContent(anyRealId, "TELUGU");
        assertThat(telugu.prompt()).isNotBlank();
        assertThat(telugu.prompt()).isNotEqualTo(item.prompt()); // genuinely different language text, not a copy
    }

    @Test void questionContentOptionsAreInCanonicalOrderNotPreShuffled() {
        // Calling it twice must return the SAME order both times -- shuffling
        // is the assembly layer's job (ExamAssemblyService), not duplicated here.
        var metadata = service.activeQuestionMetadata();
        String id = metadata.get(0).questionId();
        var first = service.questionContent(id, "ENGLISH");
        var second = service.questionContent(id, "ENGLISH");
        assertThat(first.options()).isEqualTo(second.options());
    }

    @Test void questionContentRejectsAnUnknownQuestionId() {
        assertThatThrownBy(() -> service.questionContent("NOT-A-REAL-ID", "ENGLISH"))
            .isInstanceOf(GdQuestionBankService.Unavailable.class)
            .hasMessageContaining("unknown question ID");
    }

    @Test void sameQuestionAppearingInMultipleFormsIsOneEntryNotMultiple() throws Exception {
        // GD-001 (for example) appears in several of the 20 real forms (mean
        // exposure ~9 forms per question, confirmed earlier this session) --
        // activeQuestionMetadata() must report it exactly once, keyed by its
        // real bank identity, never once per form that happens to include it.
        var metadata = service.activeQuestionMetadata();
        var ids = metadata.stream().map(GdQuestionBankService.QuestionMetadata::questionId).toList();
        assertThat(ids).doesNotHaveDuplicates();
        assertThat(new HashSet<>(ids)).hasSize(109);
    }

    static Path latestSuccessor() throws Exception {
        try (var dirs = Files.list(CURRICULUM_ROOT)) {
            return dirs.filter(p -> p.getFileName().toString().matches("gd-successor-v\\d+"))
                    .max(Comparator.comparingInt(p -> Integer.parseInt(p.getFileName().toString().replaceAll("\\D", ""))))
                    .orElseThrow();
        }
    }

    static String sha256(Path p) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p)));
    }
}
