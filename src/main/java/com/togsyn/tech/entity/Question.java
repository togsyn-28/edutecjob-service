package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Entity
@Table(name = "questions")
@Getter
@Setter
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "quiz_id")
    private Quiz quiz;

    // Stored as a string column (matches the codebase's existing convention
    // for type/status fields, e.g. WalletTransaction.txnType) rather than
    // @Enumerated -- QuizSection is used for type safety at the call site.
    @Column(name = "section")
    private String section;

    @Column(columnDefinition = "TEXT")
    private String prompt;

    @Column(name = "order_index")
    private Integer orderIndex;

    @Column(name = "points")
    private Integer points = 1;

    // Shown only on the answer sheet after submission, never during the
    // attempt -- genuinely valuable for a mock test (the actual learning
    // moment), optional per question.
    @Column(columnDefinition = "TEXT")
    private String explanation;

    // Fraction of `points` deducted for a wrong answer (e.g. 0.25, 1d/3) --
    // set by ai-service's QuizQuestionGenerationService at generation time
    // from the matching ExamCatalog.Section, read here by QuizService at
    // scoring time. null means no negative marking is configured for this
    // question's section (distinct from a verified 0.0 -- see
    // ExamCatalog.Section's own Javadoc for the same distinction).
    @Column(name = "negative_marking_fraction")
    private Double negativeMarkingFraction;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<QuestionOption> options;

}
