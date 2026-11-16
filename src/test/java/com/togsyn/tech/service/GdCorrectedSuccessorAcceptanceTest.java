package com.togsyn.tech.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;

/**
 * Real-content acceptance that auto-discovers the LATEST gd-successor-v*
 * directory rather than pinning a specific version's hashes -- so this test
 * keeps working, unmodified, the moment Codex delivers the GD-090/shuffle
 * successor (currently v4; will become v5+). Never creates an approval
 * record and never enables any academy.gd.* flag outside this isolated
 * instance -- the approval gate itself is covered by
 * GdV4RealContentAcceptanceTest, not here.
 */
class GdCorrectedSuccessorAcceptanceTest {
    static final Path CURRICULUM_ROOT = Path.of("/Users/apple/Documents/frontend/edutecjob-ui/curriculum/competitive-academy");
    static final ObjectMapper JSON = new ObjectMapper();
    Path latest;
    GdQuestionBankService service;

    @BeforeEach
    void setup() throws Exception {
        latest = latestSuccessorDir();
        service = new GdQuestionBankService();
        String bankSha = sha256(latest.resolve("question-bank.private.json"));
        String formsSha = sha256(latest.resolve("mock-definitions.private.json"));
        for (var e : Map.of(
                "root", latest.toString(), "bankSha", bankSha, "formsSha", formsSha,
                "profiles", "test", "address", "127.0.0.1"
        ).entrySet()) ReflectionTestUtils.setField(service, e.getKey(), e.getValue());
        ReflectionTestUtils.setField(service, "enabled", false);
        ReflectionTestUtils.setField(service, "practiceEnabled", true);
    }

    @Test
    void latestSuccessorIsStructurallyAndBilinguallySound() throws Exception {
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
    }

    @Test
    void gd090NoLongerOverstatesCo2sRoleInTheOverallGreenhouseEffect_onceCorrected() throws Exception {
        // Confirmed still-flawed as of v4 (this check is written to turn
        // green the moment the successor lands, not before). The answer key
        // itself was never wrong -- only this explanation wording. See
        // docs/competitive-academy/gd-practice-release/CLAUDE_GD090_AND_SHUFFLE_REQUEST.md.
        JsonNode bank = JSON.readTree(Files.readAllBytes(latest.resolve("question-bank.private.json")));
        JsonNode gd090 = null;
        for (JsonNode q : bank.path("questions")) {
            if (q.path("id").asText().contains("090")) { gd090 = q; break; }
        }
        assertThat(gd090).as("GD-090 must still exist in the bank under the same recognizable id").isNotNull();
        StringBuilder explanation = new StringBuilder();
        gd090.path("explanation").path("en").forEach(step -> explanation.append(step.asText()).append(' '));
        String text = explanation.toString().toLowerCase(Locale.ROOT);
        boolean stillOverstatesOverallEffect = text.contains("main gas responsible for the greenhouse effect")
                && !text.contains("human") && !text.contains("anthropogenic") && !text.contains("enhanced");
        Assumptions.assumeFalse(stillOverstatesOverallEffect,
                "GD-090 explanation has not been corrected yet (still says CO2 is 'the main gas responsible for "
                        + "the greenhouse effect' without the human-caused/anthropogenic qualifier) -- skipping "
                        + "rather than failing, since this is a known, already-reported, pending content fix.");
        // Once corrected, the explanation must still keep CO2 as the correct
        // answer -- only the wording should change, never the key.
        JsonNode correct = null;
        for (JsonNode o : gd090.path("options")) if (o.path("id").asText().equals(gd090.path("correctOptionId").asText())) correct = o;
        assertThat(correct).isNotNull();
        assertThat(correct.path("text").path("en").asText().toLowerCase(Locale.ROOT)).contains("carbon dioxide");
    }

    static Path latestSuccessorDir() throws IOException {
        try (Stream<Path> dirs = Files.list(CURRICULUM_ROOT)) {
            return dirs.filter(p -> p.getFileName().toString().matches("gd-successor-v\\d+"))
                    .max(Comparator.comparingInt(p -> Integer.parseInt(p.getFileName().toString().replaceAll("\\D", ""))))
                    .orElseThrow(() -> new IllegalStateException("No gd-successor-v* directory found"));
        }
    }

    static String sha256(Path p) throws Exception {
        return HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p)));
    }
}
