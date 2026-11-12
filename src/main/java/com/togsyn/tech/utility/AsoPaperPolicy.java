package com.togsyn.tech.utility;

import java.time.*;
import java.util.Set;

/** ASO-only sequential paper windows. No entity/schema or other-exam timing changes. */
public final class AsoPaperPolicy {
    public static final int PAPER_SECONDS=9000;
    private AsoPaperPolicy() {}
    public record Window(String paperId, Instant opensAt, Instant deadline) {}
    public static boolean isAso(String subCategory) { return "TGPSC_ASO".equals(subCategory); }
    public static Window window(Instant startedAt, Instant now) {
        boolean second=!now.isBefore(startedAt.plusSeconds(PAPER_SECONDS));
        return new Window(second?"PAPER_II":"PAPER_I",startedAt.plusSeconds(second?PAPER_SECONDS:0),startedAt.plusSeconds(second?PAPER_SECONDS*2L:PAPER_SECONDS));
    }
    public static boolean answerAllowed(String paper, Instant startedAt, Instant now) {
        return !now.isBefore(startedAt) && now.isBefore(startedAt.plusSeconds(PAPER_SECONDS*2L)) && window(startedAt,now).paperId().equals(paper);
    }
    public static void requireStructure(int duration, long first, long second, long total) {
        if(duration!=18000 || first!=150 || second!=150 || total!=300) throw new IllegalStateException("ASO requires two 150-question / 150-minute papers");
    }
}
