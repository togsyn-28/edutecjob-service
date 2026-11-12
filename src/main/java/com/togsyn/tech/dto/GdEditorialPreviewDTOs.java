package com.togsyn.tech.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Review projections only. Open state has neither draft keys nor explanations. */
public final class GdEditorialPreviewDTOs {
    private GdEditorialPreviewDTOs() {}
    public record Plan(String planId, String fingerprint, int questionCount,
                       Map<String,Integer> subjects, String status) {}
    public record Option(String id, Map<String,String> text) {}
    public record Question(String questionId, String subject, Map<String,String> prompt,
                           List<Option> options) {}
    public record State(String reviewId, String planId, String status, Instant createdAt,
                        Instant deadline, Instant retentionUntil, Instant serverNow,
                        List<Question> questions, Map<String,String> selections,
                        Set<String> markedForReview) {}
    public record Item(String questionId, String selectedOptionId, String draftOptionId,
                       String comparison, Map<String,List<String>> explanations,
                       List<String> pendingReview) {}
    public record Counts(int answered, int unanswered) {}
    public record Result(String reviewId, String planId, String status, Instant finalizedAt,
                         List<Item> items, Map<String,Counts> subjects) {}
}
