/** What POST /api/attempts returns: the score and, per question, the correction. */
export interface AttemptResult {
  attemptId: number;
  quizId: number;
  score: number;
  maxScore: number;
  questions: {
    questionId: number;
    text: string;
    chosenChoiceId: number | null; // null = left unanswered
    correctChoiceId: number;
    correct: boolean;
    explanation: string;
  }[];
}
