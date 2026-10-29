package com.togsyn.tech.exception;

// Distinct from AttemptExpiredException -- that's "this specific attempt's
// clock ran out," this is "you already used your one attempt on this paid,
// privately-owned quiz and it's finished, no new attempt is being created."
public class QuizAlreadyAttemptedException extends RuntimeException {

    public QuizAlreadyAttemptedException(String message) {
        super(message);
    }

}
