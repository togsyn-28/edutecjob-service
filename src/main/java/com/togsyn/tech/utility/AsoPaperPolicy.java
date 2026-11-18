package com.togsyn.tech.utility;

import java.time.*;
import java.util.Set;

/** ASO paper timing. Two genuinely different quiz shapes exist and both are
 * legitimate: the static select() path (ai-service) still assembles a single
 * quiz spanning BOTH papers back to back (300 questions / 18000 seconds,
 * sequential windows -- window()/answerAllowed() below describe exactly that
 * shape and are unchanged); dynamic assembly (the only path that has ever
 * actually run in production) always scopes one generated quiz to exactly
 * ONE paper (150 questions / PAPER_SECONDS), selected up front at generation
 * time -- there is no second window to transition into, because there is no
 * second paper in that quiz at all. isSinglePaper() is how callers tell the
 * two shapes apart from a quiz's own persisted durationSeconds, which
 * ai-service's QuizGenerationService already sets correctly for each case.
 * No entity/schema or other-exam timing changes. */
public final class AsoPaperPolicy {
    public static final int PAPER_SECONDS=9000;
    private AsoPaperPolicy() {}
    public record Window(String paperId, Instant opensAt, Instant deadline) {}
    public static boolean isAso(String subCategory) { return "TGPSC_ASO".equals(subCategory); }
    public static boolean isSinglePaper(Integer durationSeconds) { return Integer.valueOf(PAPER_SECONDS).equals(durationSeconds); }
    public static Window window(Instant startedAt, Instant now) {
        boolean second=!now.isBefore(startedAt.plusSeconds(PAPER_SECONDS));
        return new Window(second?"PAPER_II":"PAPER_I",startedAt.plusSeconds(second?PAPER_SECONDS:0),startedAt.plusSeconds(second?PAPER_SECONDS*2L:PAPER_SECONDS));
    }
    public static boolean answerAllowed(String paper, Instant startedAt, Instant now) {
        return !now.isBefore(startedAt) && now.isBefore(startedAt.plusSeconds(PAPER_SECONDS*2L)) && window(startedAt,now).paperId().equals(paper);
    }
    public static void requireStructure(int duration, long first, long second, long total) {
        boolean combined = duration==PAPER_SECONDS*2 && first==150 && second==150 && total==300;
        boolean singlePaper = isSinglePaper(duration) && total==150 && ((first==150 && second==0) || (first==0 && second==150));
        if(!combined && !singlePaper) throw new IllegalStateException("ASO requires two 150-question/150-minute papers, or one 150-question/150-minute paper");
    }
}
