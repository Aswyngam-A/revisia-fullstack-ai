package dz.revisia.ai.service;

import dz.revisia.proto.ExplainAnswerRequest;
import dz.revisia.proto.GenerateQuizRequest;
import dz.revisia.proto.GeneratedQuiz;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * What the AI can do. Two implementations: StubQuizAi (fixed fake answers, profile "stub",
 * no LLM, no key, no quota) and, later, the real one that calls Gemini or Groq.
 */
public interface QuizAi {

    GeneratedQuiz generateQuiz(GenerateQuizRequest request);

    /** Sends the explanation piece by piece to onChunk; stops early when cancelled returns true. */
    void explainAnswer(ExplainAnswerRequest request, Consumer<String> onChunk, BooleanSupplier cancelled);
}
