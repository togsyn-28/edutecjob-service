package com.togsyn.tech.service;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.*;

/**
 * Regression coverage for the 2026-11-13 "GD v7 stabilization" fix: resuming/
 * re-presenting an attempt bound to a successor that has since been retired
 * (superseded by a newer active version) must keep working against that
 * attempt's OWN original content, never silently fall back to -- or be broken
 * by -- whatever is currently active. Before this fix, the only way to recover
 * an attempt in this state was a destructive, manual database binding rewrite
 * (see GD_V7_STABILIZATION_AND_FULL_ACTIVATION.md) -- these tests exist so
 * that never has to happen again.
 */
class GdMultiVersionResolutionTest {
    @TempDir Path rootA;
    @TempDir Path rootB;
    GdQuestionBankService s;
    GdAiAssistedReviewFixture versionA, versionB;

    @BeforeEach void setup() throws Exception {
        s = new GdQuestionBankService();
        versionA = new GdAiAssistedReviewFixture(rootA);
        versionB = new GdAiAssistedReviewFixture(rootB);
        // The fixture is fully deterministic (no randomness), so A and B would
        // otherwise be byte-identical -- genuinely distinguishable content is
        // the whole point of these tests, so perturb one question's English
        // explanation in B to force every one of its hashes to differ from A's.
        ((com.fasterxml.jackson.databind.node.ArrayNode) versionB.base.bank.path("questions").get(0).path("explanation").path("en"))
            .set(0, versionB.base.json.getNodeFactory().textNode("Version B's synthetic explanation, deliberately different from A's."));
        versionA.pin(s); // version A starts out as the active version
    }

    /** Snapshot of the five academy.gd.* fields that together identify one
     * approved content version, read straight off the service -- used to
     * build the pipe-delimited academy.gd.retired-content-versions entry for
     * whichever version is being superseded. */
    String versionEntry() throws Exception {
        return String.join("|",
            (String) ReflectionTestUtils.getField(s, "root"),
            (String) ReflectionTestUtils.getField(s, "bankSha"),
            (String) ReflectionTestUtils.getField(s, "formsSha"),
            (String) ReflectionTestUtils.getField(s, "policySha"),
            (String) ReflectionTestUtils.getField(s, "aiReviewRoot"),
            (String) ReflectionTestUtils.getField(s, "aiReviewSha"));
    }

    @Test void resumingAnAttemptSurvivesANewSuccessorGoingLiveMidAttempt() throws Exception {
        // Student starts an attempt against version A.
        var started = s.prepare("M3B-AGNIVEER_GD-01-R2", "ENGLISH");
        assertThat(started.items()).hasSize(50);

        // A newer successor (version B) is deployed and promoted to active --
        // but A is correctly retired (moved into retired-content-versions)
        // rather than deleted, exactly as this fix intends.
        String retiredA = versionEntry();
        versionB.pin(s);
        ReflectionTestUtils.setField(s, "retiredContentVersionsCsv", retiredA);

        // The in-progress attempt must still resolve A's own content -- not
        // throw, and not silently substitute B's.
        var resumed = s.selectBound(started.binding());
        assertThat(resumed).isEqualTo(started);
        assertThat(resumed.binding()).isEqualTo(started.binding());

        // Starting the actual timed attempt for this already-generated quiz
        // (fresh shuffle) must also resolve A, not B.
        var newAttempt = s.prepareForNewAttempt(started.binding());
        assertThat(newAttempt.versionId()).isEqualTo(started.versionId());
        assertThat(newAttempt.items()).hasSize(50);

        // Switching display language on the same attempt must also stay on A.
        var telugu = s.inLanguage(started.binding(), "TELUGU");
        assertThat(telugu.items()).hasSize(50);
        assertThat(telugu.items().get(0).prompt()).contains("కృత్రిమ");

        // A genuinely NEW attempt created after the swap must use B, not A.
        var freshQuiz = s.prepare("M3B-AGNIVEER_GD-01-R2", "ENGLISH");
        assertThat(freshQuiz.binding()).isNotEqualTo(started.binding());
    }

    @Test void aVersionNotListedAsRetiredIsCorrectlyRejectedNotSilentlyAccepted() throws Exception {
        // Same setup as above, but WITHOUT adding A to retired-content-versions
        // -- simulates an operator forgetting the retirement step (or a truly
        // unapproved/unknown binding). This must fail exactly as it did before
        // this feature existed -- the fix is additive, not a loosening.
        var started = s.prepare("M3B-AGNIVEER_GD-01-R2", "ENGLISH");
        versionB.pin(s);
        // retiredContentVersionsCsv deliberately left blank (the default).

        assertThatThrownBy(() -> s.selectBound(started.binding()))
            .isInstanceOf(GdQuestionBankService.Unavailable.class)
            .hasMessageContaining("bound source/policy changed");
    }

    @Test void resumingARetiredVersionIsNotBlockedByItsOwnSinceExpiredReview(@TempDir Path rootC) throws Exception {
        // There's no way to get a binding referencing an expired-from-creation
        // version through the public API -- prepare() itself always enforces
        // freshness (see brandNewGenerationStillRejectsAnExpiredActiveReview),
        // so a real attempt can never be legitimately created against content
        // whose review was already stale. What this proves instead: a version
        // C whose review is expired from the start, added directly to
        // retired-content-versions and never promoted active, is still
        // resolvable via a hand-built binding referencing it -- i.e. the
        // resume path genuinely does not re-check freshness, rather than this
        // test accidentally relying on how the binding happened to be created.
        var versionC = new GdAiAssistedReviewFixture(rootC);
        ((com.fasterxml.jackson.databind.node.ArrayNode) versionC.base.bank.path("questions").get(0).path("explanation").path("en"))
            .set(0, versionC.base.json.getNodeFactory().textNode("Version C's synthetic explanation, deliberately different from A's and B's."));
        versionC.review.put("expiresAt", Instant.parse("2026-11-12T12:00:00Z").toString()); // after reviewedAt, before "now"
        String bankShaC = versionC.base.file("question-bank.private.json", versionC.base.bank);
        versionC.base.forms.put("bankSha256", bankShaC);
        String formsShaC = versionC.base.file("mock-definitions.private.json", versionC.base.forms);
        versionC.base.policy.put("bankSha256", bankShaC).put("formsSha256", formsShaC);
        String policyShaC = versionC.base.file("release-policy.private.json", versionC.base.policy);
        versionC.review.put("bankSha256", bankShaC).put("formsSha256", formsShaC);
        String reviewShaC = versionC.base.file("ai-practice-content-review.private.json", versionC.review);
        String retiredC = String.join("|", rootC.toString(), bankShaC, formsShaC, policyShaC, rootC.toString(), reviewShaC);
        ReflectionTestUtils.setField(s, "retiredContentVersionsCsv", retiredC); // A stays active, unaffected

        var handBuiltBindingForC = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(java.util.Map.of(
            "versionId", "M3B-AGNIVEER_GD-01-R2", "bankSha256", bankShaC, "formsSha256", formsShaC,
            "language", "ENGLISH", "scoringMode", GdQuestionBankService.PRACTICE_MODE,
            "scoringPolicyId", GdQuestionBankService.PRACTICE_ID, "scoringPolicyVersion", GdQuestionBankService.PRACTICE_VERSION,
            "contentApprovalSha256", reviewShaC, "contentReviewType", GdQuestionBankService.REVIEW_TYPE_AI));

        var resumed = s.selectBound(handBuiltBindingForC);
        assertThat(resumed.items()).hasSize(50);
        assertThat(resumed.items().get(0).explanation()).contains("Version C's synthetic explanation");
    }

    @Test void brandNewGenerationStillRejectsAnExpiredActiveReview() throws Exception {
        // Confirms the expiry-skip is scoped to resuming existing bindings
        // only -- it must not have accidentally loosened the check for
        // genuinely new generation against the CURRENTLY active version.
        versionA.review.put("expiresAt", Instant.parse("2026-11-12T12:00:00Z").toString());
        versionA.pin(s);

        assertThat(s.catalog().scoredAvailable()).isFalse();
        assertThatThrownBy(() -> s.prepare("M3B-AGNIVEER_GD-01-R2", "ENGLISH"))
            .hasMessageContaining("expired");
    }
}
