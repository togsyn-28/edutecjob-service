package com.togsyn.tech.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Private server source. No public endpoint; never loads from public/assets.
 * Every use rechecks explicit hashes and approvals. Draft files cannot be scored.
 * This does not modify Gemini selection or any entitlement/payment calculation.
 */
@Service
public class AsoQuestionBankService {
    @Value("${academy.aso.scored-enabled:false}") private boolean enabled;
    @Value("${academy.aso.root:}") private String root;
    @Value("${academy.aso.bank-sha256:}") private String bankSha;
    @Value("${academy.aso.blueprint-sha256:}") private String blueprintSha;
    @Value("${academy.aso.forms-sha256:}") private String formsSha;
    // Mirrors the ai-service copy's practice-enabled/practice-review-mode
    // pattern exactly (see that file for the full rationale). HUMAN is the
    // default, so nothing changes unless deliberately switched. The
    // official/scored path above (source()/requireScoredReady()) always
    // requires the full human gate regardless of this.
    public static final String HUMAN_REVIEW = "HUMAN", AI_ASSISTED = "AI_ASSISTED";
    @Value("${academy.aso.practice-enabled:false}") private boolean practiceEnabled;
    @Value("${academy.aso.practice-review-mode:HUMAN}") private String practiceReviewMode;
    @Value("${academy.aso.ai-review-root:}") private String aiReviewRoot;
    @Value("${academy.aso.ai-review-sha256:}") private String aiReviewSha;
    // A dynamic-assembly binding only ever names ONE content version by its
    // bank hash (it has no "forms" concept at all -- see encodeBinding()).
    // Without this, resolveDynamicBinding() hard-required the binding's
    // approvedBankVersionId to equal whatever is CURRENTLY active, so any
    // in-progress/pending ASO attempt became permanently unresolvable the
    // moment the active version rotated -- confirmed as a real, reproduced
    // incident during this same engagement's GD content-rotation work
    // (GD has an identical, still-unfixed gap for its own dynamic bindings).
    // Format mirrors GdQuestionBankService.retiredContentVersionsCsv exactly:
    // "root|bankSha256|blueprintSha256|formsSha256" per entry, ';'-separated.
    // A version's hash should stay listed here forever once retired --
    // "no longer active" and "no longer resolvable" are different questions.
    @Value("${academy.aso.retired-content-versions:}") private String retiredContentVersionsCsv;
    private final ObjectMapper mapper = new ObjectMapper();
    public record Option(String id, String text) {}
    public record Item(String id, String paperId, String prompt, String explanation,
                       List<Option> options, String correctOptionId, int correctMarks, double negativeFraction) {}
    private record ContentVersion(String root, String bankSha, String blueprintSha, String formsSha) {}
    private record Source(JsonNode bank, JsonNode blueprint, JsonNode forms) {}
    private static void check(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException("ASO unavailable: " + reason);
    }
    private JsonNode read(String name, String expected) throws Exception {
        return readAt(root, name, expected);
    }
    private JsonNode readAt(String location, String name, String expected) throws Exception {
        check(location != null && !location.isBlank(), "private source root required");
        check(expected != null && expected.matches("[0-9a-f]{64}"), "explicit source hash required");
        Path folder = Path.of(location).toRealPath();
        Path file = folder.resolve(name);
        check(!Files.isSymbolicLink(file) && file.toRealPath().startsWith(folder), "unsafe source path");
        byte[] raw = Files.readAllBytes(file);
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));
        check(expected.equals(sha), "source identity changed");
        return mapper.readTree(raw);
    }
    private void approved(JsonNode node) {
        check("APPROVED".equals(node.path("status").asText()), "draft/unapproved source");
        for (String key : List.of("active", "published", "studentAccessible", "scoredEligible", "educatorApproved", "teluguApproved"))
            check(node.path(key).isBoolean() && node.path(key).asBoolean(), "approval/activation missing: " + key);
    }
    private Source source() {
        check(enabled, "disabled; marking and content approval pending");
        check(root != null && !root.isBlank(), "private source root required");
        try {
            JsonNode bank = read("question-bank.private.json", bankSha);
            JsonNode blueprint = read("blueprint.v1.json", blueprintSha);
            JsonNode forms = read("mock-definitions.private.json", formsSha);
            approved(bank); approved(blueprint); approved(forms);
            check("1.0.0".equals(bank.path("schemaVersion").asText()) &&
                    "1.0.0".equals(blueprint.path("schemaVersion").asText()) &&
                    "1.0.0".equals(forms.path("schemaVersion").asText()), "unsupported version");
            check("TGPSC_ASO".equals(bank.path("examId").asText()) && "TGPSC_ASO".equals(forms.path("examId").asText()), "wrong examination");
            check(forms.path("bankSha256").asText().equals(bankSha) && forms.path("blueprintSha256").asText().equals(blueprintSha), "form/source binding");
            check(bank.path("bankVersion").asText().equals(forms.path("bankVersion").asText()) && bank.path("bankVersion").asText().equals(blueprint.path("bankVersion").asText()), "bank version binding");
            check(blueprint.path("officialMarkingVerified").asBoolean(false), "official marking pending");
            check(blueprint.path("correctAnswerMarks").isIntegralNumber() && blueprint.path("correctAnswerMarks").asInt() > 0, "correct marks pending");
            check(blueprint.path("wrongAnswerPenalty").isNumber() && blueprint.path("wrongAnswerPenalty").asDouble() >= 0 && blueprint.path("wrongAnswerPenalty").asDouble() <= 1, "wrong-answer fraction pending");
            check(blueprint.path("papers").size()==2, "two papers required");
            Set<String> blueprintPapers=new HashSet<>();
            for (JsonNode paper : blueprint.path("papers")) {
                check(blueprintPapers.add(paper.path("paperId").asText()) && paper.path("questionCount").asInt()==150 && paper.path("durationSeconds").asInt()==9000, "wrong paper structure");
            }
            check(blueprintPapers.equals(Set.of("PAPER_I","PAPER_II")), "wrong paper identities");
            Set<String> ids=new HashSet<>();Map<String,JsonNode> questions=new HashMap<>();
            for(JsonNode q:bank.path("questions")) {
                check(ids.add(q.path("id").asText()) && !q.path("id").asText().isBlank(), "duplicate/empty question ID");
                check("APPROVED".equals(q.path("status").asText()) && q.path("educatorApproved").asBoolean() && q.path("teluguApproved").asBoolean(), "question review pending");
                questions.put(q.path("id").asText(),q);
                check(q.path("options").size()==4, "four options required");
                Set<String> optionIds=new HashSet<>();
                for(JsonNode o:q.path("options")) check(optionIds.add(o.path("id").asText()), "duplicate option ID");
                check(optionIds.equals(Set.of("A","B","C","D")) && optionIds.contains(q.path("correctOptionId").asText()), "invalid stored answer");
                for(String lang:List.of("en","te")) {
                    check(!q.path("question").path(lang).asText().isBlank() && !q.path("explanation").path(lang).asText().isBlank(), "missing bilingual content");
                    for(JsonNode o:q.path("options")) check(!o.path("text").path(lang).asText().isBlank(), "empty option");
                }
            }
            check(forms.path("forms").size()==20, "twenty complete versions required");
            Set<String> versionIds=new HashSet<>();Set<Set<String>> questionSets=new HashSet<>();
            for(JsonNode form:forms.path("forms")) {
                check(versionIds.add(form.path("versionId").asText()), "duplicate version ID");
                approved(form);
                check(form.path("papers").size()==2, "incomplete form");
                Set<String> used=new HashSet<>();Set<String> papers=new HashSet<>();
                for(JsonNode paper:form.path("papers")) {
                    check(papers.add(paper.path("paperId").asText()) && paper.path("questionIds").size()==150 && paper.path("durationSeconds").asInt()==9000, "invalid paper");
                    Map<String,Integer> counts=new HashMap<>();
                    for(JsonNode id:paper.path("questionIds")) {
                        check(ids.contains(id.asText()) && used.add(id.asText()), "unknown/repeated question");
                        JsonNode q=questions.get(id.asText());
                        check(paper.path("paperId").asText().equals(q.path("paperId").asText()), "question assigned to wrong paper");
                        counts.merge(q.path("topic").asText(),1,Integer::sum);
                    }
                    JsonNode quotas=blueprint.path("editorialTopicCounts").path(paper.path("paperId").asText());
                    check(quotas.isObject() && counts.size()==quotas.size(), "missing topic blueprint");
                    var fields=quotas.fields();
                    while(fields.hasNext()) { var quota=fields.next();check(counts.getOrDefault(quota.getKey(),0)==quota.getValue().asInt(), "subject quota mismatch"); }
                }
                check(papers.equals(Set.of("PAPER_I","PAPER_II")), "paper identity mismatch");
                check(questionSets.add(Set.copyOf(used)), "duplicate sorted question set");
            }
            return new Source(bank,blueprint,forms);
        } catch (IllegalStateException e) { throw e; }
        catch (Exception e) { throw new IllegalStateException("ASO unavailable: source validation failed"); }
    }
    public void requireScoredReady() { source(); }

    /** Same structural/identity/hash/schema validation as source() (private
     * source root, exact pinned content hash, exam identity, two-paper
     * structure, four-option/valid-answer shape per question) but does NOT
     * require the bank-wide or per-question APPROVED/educatorApproved/
     * teluguApproved booleans source() enforces -- that all-or-nothing gate
     * is right for the existing static select() path (which draws from ALL
     * 20 pre-built forms, so every question any form could reference must
     * already be approved), but wrong for a per-question dynamic pool: a
     * bank that is mostly draft content should report most questions
     * individually ineligible, not fail outright for every student. See
     * activeQuestionMetadata() below, which layers real per-question
     * approval back on top of this. source()/select()/requireScoredReady()
     * are completely unchanged by this method's existence. */
    private ContentVersion activeVersion() {
        return new ContentVersion(root, bankSha, blueprintSha, formsSha);
    }
    private List<ContentVersion> retiredVersions() {
        List<ContentVersion> versions = new ArrayList<>();
        if (retiredContentVersionsCsv == null || retiredContentVersionsCsv.isBlank()) return versions;
        for (String entry : retiredContentVersionsCsv.split(";")) {
            if (entry.isBlank()) continue;
            String[] p = entry.strip().split("\\|", 4);
            check(p.length == 4, "malformed academy.aso.retired-content-versions entry");
            versions.add(new ContentVersion(p[0], p[1], p[2], p[3]));
        }
        return versions;
    }
    /** A dynamic binding only ever names a bank hash -- resolves it against
     * the active version first, then every retired one, so an attempt bound
     * to a superseded version keeps working forever (its files are never
     * deleted, only moved out of the active mount). Returns null, never
     * throws, if genuinely not found anywhere -- the caller turns that into
     * its own precise error, same contract as GdQuestionBankService's
     * resolveVersion(). */
    private ContentVersion resolveVersionByBankSha(String bankSha256) {
        ContentVersion active = activeVersion();
        if (Objects.equals(active.bankSha(), bankSha256)) return active;
        for (ContentVersion v : retiredVersions()) if (Objects.equals(v.bankSha(), bankSha256)) return v;
        return null;
    }
    private Source rawSource() { return rawSource(activeVersion()); }
    private Source rawSource(ContentVersion ctx) {
        check(ctx.root() != null && !ctx.root().isBlank(), "private source root required");
        try {
            JsonNode bank = readAt(ctx.root(), "question-bank.private.json", ctx.bankSha());
            JsonNode blueprint = readAt(ctx.root(), "blueprint.v1.json", ctx.blueprintSha());
            JsonNode forms = readAt(ctx.root(), "mock-definitions.private.json", ctx.formsSha());
            check("1.0.0".equals(bank.path("schemaVersion").asText()) &&
                    "1.0.0".equals(blueprint.path("schemaVersion").asText()), "unsupported version");
            check("TGPSC_ASO".equals(bank.path("examId").asText()), "wrong examination");
            check(bank.path("bankVersion").asText().equals(blueprint.path("bankVersion").asText()), "bank version binding");
            // Marking scheme is a bank-wide prerequisite, not a per-question
            // approval judgment -- there is no "individually eligible" marks
            // value, so (unlike the APPROVED/educatorApproved/teluguApproved
            // booleans this method deliberately skips) this stays a hard gate
            // here too. The real v5 draft blueprint has this null/false today
            // (status DRAFT_BLOCKED_FOR_SCORED_USE) -- confirmed directly
            // against the file, not assumed.
            check(blueprint.path("officialMarkingVerified").asBoolean(false), "official marking pending");
            check(blueprint.path("correctAnswerMarks").isIntegralNumber() && blueprint.path("correctAnswerMarks").asInt() > 0, "correct marks pending");
            check(blueprint.path("wrongAnswerPenalty").isNumber() && blueprint.path("wrongAnswerPenalty").asDouble() >= 0 && blueprint.path("wrongAnswerPenalty").asDouble() <= 1, "wrong-answer fraction pending");
            check(blueprint.path("papers").size() == 2, "two papers required");
            Set<String> blueprintPapers = new HashSet<>();
            for (JsonNode paper : blueprint.path("papers"))
                check(blueprintPapers.add(paper.path("paperId").asText()) && paper.path("questionCount").asInt() == 150
                        && paper.path("durationSeconds").asInt() == 9000, "wrong paper structure");
            check(blueprintPapers.equals(Set.of("PAPER_I", "PAPER_II")), "wrong paper identities");
            Set<String> ids = new HashSet<>();
            for (JsonNode q : bank.path("questions")) {
                check(ids.add(q.path("id").asText()) && !q.path("id").asText().isBlank(), "duplicate/empty question ID");
                check(q.path("options").size() == 4, "four options required");
                Set<String> optionIds = new HashSet<>();
                for (JsonNode o : q.path("options")) check(optionIds.add(o.path("id").asText()), "duplicate option ID");
                check(optionIds.equals(Set.of("A", "B", "C", "D")) && optionIds.contains(q.path("correctOptionId").asText()), "invalid stored answer");
                check(Set.of("PAPER_I", "PAPER_II").contains(q.path("paperId").asText()), "unknown paper assignment");
                for (String lang : List.of("en", "te")) {
                    check(!q.path("question").path(lang).asText().isBlank() && !q.path("explanation").path(lang).asText().isBlank(), "missing bilingual content");
                    for (JsonNode o : q.path("options")) check(!o.path("text").path(lang).asText().isBlank(), "empty option");
                }
            }
            return new Source(bank, blueprint, forms);
        } catch (IllegalStateException e) { throw e; }
        catch (Exception e) { throw new IllegalStateException("ASO unavailable: source validation failed"); }
    }

    public static final String DYNAMIC_MODE = GdQuestionBankService.DYNAMIC_MODE;

    /** The real identity of the version rawSource()/activeQuestionMetadata()
     * are currently serving from -- callers building a dynamic blueprint for
     * ASO should use exactly this value as ExamBlueprint.approvedBankVersionId().
     * A cheap in-memory accessor, deliberately NOT re-reading/re-validating
     * the file (mirrors GdQuestionBankService.activeVersionId() exactly) --
     * it's called repeatedly per topic/difficulty bucket during assembly, and
     * the pinned hash itself already is the version identity. */
    public String activeVersionId() {
        return bankSha;
    }

    /** One real question's selection-relevant metadata, difficulty mapped to
     * the exam-agnostic Easy/Medium/Hard vocabulary ExamAssemblyService/
     * ApprovedQuestionPool use (the real bank stores BASIC/MEDIUM/HIGH).
     * individuallyEligible is recomputed directly from this question's own
     * status/educatorApproved/teluguApproved fields every call -- never
     * trusted from any bank-wide summary -- so a draft bank (today: all 882
     * questions, none individually approved) correctly reports every
     * question ineligible without throwing. */
    public record QuestionMetadata(String questionId, String paperId, String topic, String difficulty,
                                    boolean individuallyEligible, String ineligibleReason) {}

    private static String mapDifficulty(String raw) {
        return switch (raw) {
            case "BASIC" -> "Easy";
            case "MEDIUM" -> "Medium";
            case "HIGH" -> "Hard";
            default -> throw new IllegalStateException("ASO unavailable: unknown difficulty " + raw);
        };
    }

    private record AiReviewFacts(Set<String> reviewed, Set<String> excluded) {}
    private AiReviewFacts aiReviewFacts() {
        if (!(practiceEnabled && AI_ASSISTED.equals(practiceReviewMode))) return new AiReviewFacts(Set.of(), Set.of());
        try {
            JsonNode review = readAt(aiReviewRoot, "ai-practice-content-review.private.json", aiReviewSha);
            Set<String> reviewed = new HashSet<>(), excluded = new HashSet<>();
            for (JsonNode id : review.path("reviewedQuestionIds")) reviewed.add(id.asText());
            for (JsonNode id : review.path("excludedQuestionIds")) excluded.add(id.asText());
            return new AiReviewFacts(reviewed, excluded);
        } catch (Exception ex) {
            throw new IllegalStateException("ASO unavailable: AI practice review source validation failed");
        }
    }

    public List<QuestionMetadata> activeQuestionMetadata() {
        Source s = rawSource();
        boolean aiAssisted = practiceEnabled && AI_ASSISTED.equals(practiceReviewMode);
        AiReviewFacts facts = aiAssisted ? aiReviewFacts() : null;
        List<QuestionMetadata> result = new ArrayList<>();
        for (JsonNode q : s.bank().path("questions")) {
            String id = q.path("id").asText();
            boolean eligible; String reason;
            if (aiAssisted) {
                eligible = facts.reviewed().contains(id) && !facts.excluded().contains(id);
                reason = eligible ? null : (facts.excluded().contains(id)
                    ? "excluded by AI-assisted content review" : "not yet covered by AI-assisted content review");
            } else {
                eligible = "APPROVED".equals(q.path("status").asText())
                        && q.path("educatorApproved").isBoolean() && q.path("educatorApproved").asBoolean()
                        && q.path("teluguApproved").isBoolean() && q.path("teluguApproved").asBoolean();
                reason = eligible ? null : "question not yet individually approved (status/educator/Telugu review pending)";
            }
            result.add(new QuestionMetadata(id, q.path("paperId").asText(), q.path("topic").asText(),
                    mapDifficulty(q.path("difficulty").asText()), eligible, reason));
        }
        return result;
    }

    /** Full bilingual content + correct answer for exactly one question from
     * the active rawSource() version, addressed directly by ID -- the dynamic,
     * per-question (not per-form) path's equivalent of select()'s per-form
     * lookup. Does not re-check individual eligibility; callers are expected
     * to have already selected only IDs activeQuestionMetadata() reported as
     * individuallyEligible. Options are returned in canonical (unshuffled)
     * stored order -- shuffling for presentation is ExamAssemblyService's job. */
    public Item questionContent(String questionId, String language) { return questionContent(questionId, language, activeVersion()); }
    private Item questionContent(String questionId, String language, ContentVersion ctx) {
        Source s = rawSource(ctx);
        JsonNode match = null;
        for (JsonNode q : s.bank().path("questions")) {
            if (questionId.equals(q.path("id").asText())) { match = q; break; }
        }
        check(match != null, "unknown question ID");
        String lang = "TELUGU".equals(language) ? "te" : "en";
        List<Option> options = new ArrayList<>();
        for (JsonNode o : match.path("options")) options.add(new Option(o.path("id").asText(), o.path("text").path(lang).asText()));
        return new Item(questionId, match.path("paperId").asText(), match.path("question").path(lang).asText(),
                match.path("explanation").path(lang).asText(), List.copyOf(options), match.path("correctOptionId").asText(),
                s.blueprint().path("correctAnswerMarks").asInt(), s.blueprint().path("wrongAnswerPenalty").asDouble());
    }

    public static boolean isDynamicBinding(String binding) {
        try {
            return binding != null && DYNAMIC_MODE.equals(new ObjectMapper().readTree(binding).path("mode").asText());
        } catch (Exception ex) { return false; }
    }

    /** Re-fetches full content for the exact question IDs a dynamic binding
     * already names, in their stored order -- never re-selects. Mirrors
     * GdQuestionBankService.resolveDynamicBinding()'s role exactly. */
    public List<Item> resolveDynamicBinding(String binding, String language) {
        try {
            JsonNode b = mapper.readTree(binding);
            check(DYNAMIC_MODE.equals(b.path("mode").asText()), "not a dynamic-assembly binding");
            ContentVersion ctx = resolveVersionByBankSha(b.path("approvedBankVersionId").asText());
            check(ctx != null, "bound dynamic-assembly content version is neither active nor a known retired version");
            check(language != null && Set.of("ENGLISH", "TELUGU").contains(language), "English/Telugu required");
            List<String> ids = new ArrayList<>();
            for (JsonNode id : b.path("questionIds")) ids.add(id.asText());
            check(!ids.isEmpty(), "empty dynamic-assembly binding");
            List<Item> items = new ArrayList<>();
            for (String id : ids) items.add(questionContent(id, language, ctx));
            return List.copyOf(items);
        } catch (IllegalStateException e) { throw e; }
        catch (Exception e) { throw new IllegalStateException("ASO unavailable: invalid dynamic-assembly binding"); }
    }
    public List<Item> select(String tier, String language, String identity) {
        check(Set.of("BASIC","MEDIUM","HIGH").contains(tier), "unknown tier");
        check(Set.of("ENGLISH","TELUGU").contains(language), "ASO supports English/Telugu");
        Source source=source();
        List<JsonNode> candidates=new ArrayList<>();
        for(JsonNode f:source.forms.path("forms")) if(tier.equals(f.path("tier").asText())) candidates.add(f);
        check(!candidates.isEmpty(), "tier has no versions");
        JsonNode form=candidates.get(Math.floorMod(identity.hashCode(),candidates.size()));
        Map<String,JsonNode> index=new HashMap<>();
        for(JsonNode q:source.bank.path("questions")) index.put(q.path("id").asText(),q);
        String lang="TELUGU".equals(language)?"te":"en";
        List<Item> result=new ArrayList<>();
        for(JsonNode p:form.path("papers")) for(JsonNode id:p.path("questionIds")) {
            JsonNode q=index.get(id.asText());
            check(p.path("paperId").asText().equals(q.path("paperId").asText()), "question assigned to wrong paper");
            List<Option> options=new ArrayList<>();
            for(JsonNode o:q.path("options")) options.add(new Option(o.path("id").asText(),o.path("text").path(lang).asText()));
            result.add(new Item(id.asText(),p.path("paperId").asText(),q.path("question").path(lang).asText(),q.path("explanation").path(lang).asText(),List.copyOf(options),q.path("correctOptionId").asText(),source.blueprint.path("correctAnswerMarks").asInt(),source.blueprint.path("wrongAnswerPenalty").asDouble()));
        }
        return List.copyOf(result);
    }
}
