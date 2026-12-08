package dz.revisia.quiz.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dz.revisia.quiz.dto.QuizDto;
import dz.revisia.quiz.entity.Difficulty;
import dz.revisia.quiz.entity.Quiz;
import dz.revisia.quiz.entity.QuizStatus;
import dz.revisia.quiz.repository.QuizRepository;
import dz.revisia.quiz.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

// No database, no gRPC, no LLM: the repository and the generator are mocks.
@ExtendWith(MockitoExtension.class)
class QuizRequestServiceTest {

    private static final CurrentUser TEACHER = new CurrentUser(1L, "TEACHER");
    private static final CurrentUser STUDENT = new CurrentUser(101L, "STUDENT");

    @Mock
    QuizRepository quizRepository;
    @Mock
    QuizGenerationService generationService;

    QuizRequestService service;

    @BeforeEach
    void setUp() {
        service = new QuizRequestService(quizRepository, generationService);
    }

    private void saveReturnsItsArgumentWithId() {
        when(quizRepository.save(any(Quiz.class))).thenAnswer(call -> {
            Quiz quiz = call.getArgument(0);
            ReflectionTestUtils.setField(quiz, "id", 42L);
            return quiz;
        });
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 4, 21, 100})
    void refusesAQuestionCountOutsideFiveToTwenty(int count) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.requestQuiz(TEACHER, 1L, Difficulty.EASY, count));

        assertEquals(400, e.getStatusCode().value());
        verify(quizRepository, never()).save(any());
        verify(generationService, never()).generate(any()); // nothing is saved and nothing starts
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 12, 20})
    void acceptsAQuestionCountFromFiveToTwenty(int count) {
        saveReturnsItsArgumentWithId();

        QuizDto dto = service.requestQuiz(TEACHER, 1L, Difficulty.MEDIUM, count);

        assertEquals(count, dto.questionCount());
    }

    @Test
    void savesAGeneratingQuizOwnedByTheTeacherAndStartsTheGenerationOnce() {
        saveReturnsItsArgumentWithId();

        QuizDto dto = service.requestQuiz(TEACHER, 7L, Difficulty.HARD, 10);

        ArgumentCaptor<Quiz> saved = ArgumentCaptor.forClass(Quiz.class);
        verify(quizRepository).save(saved.capture());
        assertEquals(QuizStatus.GENERATING, saved.getValue().getStatus());
        assertEquals(1L, saved.getValue().getTeacherId());
        assertEquals(7L, saved.getValue().getCourseId());
        assertEquals(Difficulty.HARD, saved.getValue().getDifficulty());
        verify(generationService).generate(42L); // exactly once, with the id of the saved quiz
        assertEquals(QuizStatus.GENERATING, dto.status()); // the answer does not wait for the AI
        assertEquals(0, dto.questions().size());
    }

    @Test
    void aStudentCannotRequestAQuiz() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.requestQuiz(STUDENT, 1L, Difficulty.EASY, 5));

        assertEquals(403, e.getStatusCode().value());
        verify(quizRepository, never()).save(any());
        verify(generationService, never()).generate(any());
    }

    @Test
    void difficultyIsRequired() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.requestQuiz(TEACHER, 1L, null, 5));

        assertEquals(400, e.getStatusCode().value());
        verify(quizRepository, never()).save(any());
    }
}
