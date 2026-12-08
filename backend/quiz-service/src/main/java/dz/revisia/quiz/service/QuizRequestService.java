package dz.revisia.quiz.service;

import dz.revisia.quiz.dto.QuizDto;
import dz.revisia.quiz.entity.Difficulty;
import dz.revisia.quiz.entity.Quiz;
import dz.revisia.quiz.repository.QuizRepository;
import dz.revisia.quiz.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Step 1 of the teacher scenario: ask for a quiz. It saves a quiz with status GENERATING and RETURNS AT ONCE;
 * the real work happens in the background (QuizGenerationService).
 * Not @Transactional on purpose: save() commits before the background thread starts, so that thread finds the quiz.
 */
@Service
public class QuizRequestService {

    static final int MIN_QUESTIONS = 5; // a quiz has 5 to 20 questions
    static final int MAX_QUESTIONS = 20;
    static final String PLACEHOLDER_TITLE = "Quiz en cours de génération"; // replaced by the AI's title

    private final QuizRepository quizRepository;
    private final QuizGenerationService generationService;

    public QuizRequestService(QuizRepository quizRepository, QuizGenerationService generationService) {
        this.quizRepository = quizRepository;
        this.generationService = generationService;
    }

    public QuizDto requestQuiz(CurrentUser user, Long courseId, Difficulty difficulty, int questionCount) {
        user.requireRole("TEACHER");
        if (difficulty == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The difficulty is required");
        }
        if (questionCount < MIN_QUESTIONS || questionCount > MAX_QUESTIONS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The number of questions must be between " + MIN_QUESTIONS + " and " + MAX_QUESTIONS);
        }
        Quiz quiz = quizRepository.save(new Quiz(courseId, user.id(), PLACEHOLDER_TITLE, difficulty, questionCount));
        generationService.generate(quiz.getId()); // @Async: returns immediately
        return QuizDto.from(quiz, true);
    }
}
