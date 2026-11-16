package com.togsyn.tech.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;

/**
 * Phase 3 real-content acceptance (CLAUDE — AGNIVEER GD FINAL RELEASE READINESS).
 * Points GdQuestionBankService at the ACTUAL pinned v4 private files (read-only
 * copy), not GdTestFixture's synthetic bank. Never touches production, never
 * creates/modifies a practice-content-approval.private.json, never enables any
 * academy.gd.* flag outside this isolated test instance.
 */
class GdV4RealContentAcceptanceTest {
    static final String REAL_ROOT = "/Users/apple/Documents/frontend/edutecjob-ui/curriculum/competitive-academy/gd-successor-v4";
    static final String BANK_SHA = "babb83454cd6bfe32cf797d203114c6f7d76b1aaa58159a0807ef39e96e2c4ed";
    static final String FORMS_SHA = "1184d9f3a4a525c5587fe71b93c2c085e9eea4d6fadbb703a7c1b635936821c8";
    static final String POLICY_SHA = "40f7ff1bb260045e0c0c63ffd55ce23f19ee526beb92944f7ed5e27cdcc70a6f";
    @TempDir Path emptyApprovalRoot;
    GdQuestionBankService service;

    @BeforeEach
    void setup() {
        service = new GdQuestionBankService();
        for (var e : Map.of(
                "root", REAL_ROOT, "bankSha", BANK_SHA, "formsSha", FORMS_SHA, "policySha", POLICY_SHA,
                "profiles", "test", "address", "127.0.0.1",
                "practiceApprovalRoot", emptyApprovalRoot.toString(), "practiceApprovalSha", "0".repeat(64)
        ).entrySet()) ReflectionTestUtils.setField(service, e.getKey(), e.getValue());
        ReflectionTestUtils.setField(service, "enabled", false);
        ReflectionTestUtils.setField(service, "practiceEnabled", true);
        ReflectionTestUtils.setField(service, "practiceHistoryEnabled", true);
    }

    @Test
    void contentHashesMatchPinnedValues() throws Exception {
        assertThat(sha256(Path.of(REAL_ROOT, "question-bank.private.json"))).isEqualTo(BANK_SHA);
        assertThat(sha256(Path.of(REAL_ROOT, "mock-definitions.private.json"))).isEqualTo(FORMS_SHA);
        assertThat(sha256(Path.of(REAL_ROOT, "release-policy.private.json"))).isEqualTo(POLICY_SHA);
    }

    @Test
    void sourceValidationPassesForAllTwentyRealFormsStructureAndBilingualCompleteness() throws Exception {
        // Calls the private source() method directly, independent of the
        // approval gate entirely -- this is the method that validates schema
        // version, per-question structure (4 options, bilingual prompt/
        // explanation/options all non-blank) for every one of the 109 real
        // questions, and per-form structure (exactly 50 questions, correct
        // subject quotas, no repeated question across the 20 forms) for every
        // one of the 20 real forms. If this returns without throwing, that is
        // a genuine, independent proof of structural + bilingual acceptance
        // across the whole real v4 bank -- nothing here touches the approval
        // gate (that's verified separately below).
        // source() now takes an explicit ContentVersion context (see the
        // 2026-11-13 multi-version-resolution change) instead of reading the
        // single pinned root/bankSha/formsSha fields directly -- activeVersion()
        // builds exactly that context from this test's own pinned fields.
        var activeVersionMethod = GdQuestionBankService.class.getDeclaredMethod("activeVersion");
        activeVersionMethod.setAccessible(true);
        Object contentVersion = activeVersionMethod.invoke(service);
        var sourceMethod = GdQuestionBankService.class.getDeclaredMethod("source", contentVersion.getClass());
        sourceMethod.setAccessible(true);
        Object source = sourceMethod.invoke(service, contentVersion);
        assertThat(source).isNotNull();
        var versionsField = source.getClass().getDeclaredMethod("versions");
        versionsField.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, JsonNode> versions = (Map<String, JsonNode>) versionsField.invoke(source);
        assertThat(versions).hasSize(20);
        var questionsField = source.getClass().getDeclaredMethod("questions");
        questionsField.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, JsonNode> questions = (Map<String, JsonNode>) questionsField.invoke(source);
        assertThat(questions).hasSize(109);
        for (var form : versions.values()) {
            assertThat(form.path("questionIds")).hasSize(50);
        }
    }

    @Test
    void allTwentyRealFormsBlockedByApprovalGateInBothLanguages() {
        // Separately: prepare() (which calls source() then the approval gate)
        // must fail for every form in both languages, since no genuine
        // practice-content-approval.private.json exists (this test does not
        // create one). The exact failure reason varies by how far the gate
        // got (missing-file vs. a present-but-unapproved record) -- both are
        // legitimate expressions of the same safeguard holding; this asserts
        // only that access is denied, not a specific wording.
        ObjectMapper json = new ObjectMapper();
        List<String> planIds;
        try {
            JsonNode forms = json.readTree(Files.readAllBytes(Path.of(REAL_ROOT, "mock-definitions.private.json")));
            planIds = new ArrayList<>();
            forms.path("plans").forEach(p -> planIds.add(p.path("planId").asText()));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        assertThat(planIds).hasSize(20);
        for (String planId : planIds) {
            for (String lang : List.of("ENGLISH", "TELUGU")) {
                assertThatThrownBy(() -> service.prepare(planId, lang))
                        .isInstanceOf(GdQuestionBankService.Unavailable.class);
            }
        }
    }

    @Test
    void catalogReportsNotReadyWithoutGenuineApproval() {
        // Correct, designed behavior: the real v4 content is structurally sound
        // but is NOT served as "ready" for practice until a genuine human
        // approval record exists. This is the content-approval safeguard
        // holding, not a defect -- and this test does not create that record.
        var catalog = service.catalog();
        assertThat(catalog.scoredAvailable()).isFalse();
        assertThat(catalog.forms()).hasSize(20);
        assertThat(catalog.forms()).allMatch(f -> f.questionCount() == 50 && f.durationSeconds() == 3600);
    }

    @Test
    void officialScoredPathAlsoCorrectlyBlocked() {
        // Separately confirm the OTHER path (official scoring) is blocked too,
        // for its own distinct reason (release-policy.private.json is DRAFT,
        // officialScoringVerified=false) -- not conflating the two gates.
        ReflectionTestUtils.setField(service, "enabled", true);
        ReflectionTestUtils.setField(service, "practiceEnabled", false);
        assertThatThrownBy(() -> service.prepare("M3B-AGNIVEER_GD-01-R2", "ENGLISH"))
                .isInstanceOf(GdQuestionBankService.Unavailable.class);
        assertThat(service.catalog().scoredAvailable()).isFalse();
    }

    static String sha256(Path p) throws Exception {
        return java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p)));
    }
}
