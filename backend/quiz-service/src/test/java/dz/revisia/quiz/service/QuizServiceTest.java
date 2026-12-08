package dz.revisia.quiz.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dz.revisia.quiz.dto.AnswerKeyDto;
import dz.revisia.quiz.dto.QuestionInput;
import dz.revisia.quiz.dto.QuestionInput.ChoiceInput;
import dz.revisia.quiz.dto.QuizDto;
import dz.revisia.quiz.entity.Choice;
import dz.revisia.quiz.entity.Difficulty;
import dz.revisia.quiz.entity.Question;
import dz.revisia.quiz.entity.Quiz;
import dz.revisia.quiz.entity.QuizStatus;
import dz.revisia.quiz.repository.QuestionRepository;
import dz.revisia.quiz.repository.QuizRepository;
import dz.revisia.quiz.security.CurrentUser;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

// The core rules of the project: no database, no Spring, no LLM. The repositories are mocks.
@ExtendWith(MockitoExtension.class)
class QuizServiceTest {

    private static final CurrentUser TEACHER_1 = new CurrentUser(1L, "TEACHER");
    private static final CurrentUser TEACHER_2 = new CurrentUser(2L, "TEACHER");
    private static final CurrentUser STUDENT = new CurrentUser(101L, "STUDENT");

    @Mock
    QuizRepository quizRepository;
    @Mock
    QuestionRepository questionRepository;

    QuizService service;

    @BeforeEach
    void setUp() {
        service = new QuizService(quizRepository, questionRepository);
    }

    // A quiz of teacher 1 with 2 questions of 4 choices (the 1st choice is the correct one)
    private Quiz quiz(QuizStatus status) {
        Quiz quiz = new Quiz(10L, 1L, "Quiz", Difficulty.MEDIUM, 5);
        ReflectionTestUtils.setField(quiz, "id", 100L);
        quiz.setStatus(status);
        for (int q = 1; q <= 2; q++) {
            Question question = new Question(q, "Question " + q, "Explication " + q);
            ReflectionTestUtils.setField(question, "id", 200L + q);
            for (int c = 1; c <= 4; c++) {
                Choice choice = new Choice(c, "Choix " + c, c == 1);
                ReflectionTestUtils.setField(choice, "id", 300L + q * 10 + c);
                question.addChoice(choice);
            }
            quiz.addQuestion(question);
        }
        return quiz;
    }

    private QuestionInput input(int correctCount, int choiceCount) {
        List<ChoiceInput> choices = new java.util.ArrayList<>();
        for (int i = 0; i < choiceCount; i++) {
            choices.add(new ChoiceInput("Nouveau choix " + i, i < correctCount));
        }
        return new QuestionInput("Nouvelle question", "Nouvelle explication", choices);
    }

    private int statusOf(ResponseStatusException e) {
        return e.getStatusCode().value();
    }

    // ---------- "students never see a non-published quiz" ----------

    @ParameterizedTest
    @EnumSource(value = QuizStatus.class, names = {"GENERATING", "DRAFT", "FAILED"})
    void studentCannotGetAQuizThatIsNotPublished(QuizStatus status) {
        when(quizRepository.findById(100L)).thenReturn(Optional.of(quiz(status)));

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.getQuiz(STUDENT, 100L));

        assertEquals(404, statusOf(e)); // same answer as an unknown id: the quiz "does not exist" for them
    }

    @Test
    void studentGetsAPublishedQuizWithoutTheAnswers() {
        when(quizRepository.findById(100L)).thenReturn(Optional.of(quiz(QuizStatus.PUBLISHED)));

        QuizDto dto = service.getQuiz(STUDENT, 100L);

        assertEquals(2, dto.questions().size());
        dto.questions().forEach(q -> {
            assertNull(q.explanation());
            q.choices().forEach(c -> assertNull(c.correct()));
        });
    }

    @Test
    void publishedListAsksOnlyForPublishedQuizzesAndHidesTheAnswers() {
        when(quizRepository.findByStatusOrderByPublishedAtDesc(QuizStatus.PUBLISHED))
                .thenReturn(List.of(quiz(QuizStatus.PUBLISHED)));

        List<QuizDto> list = service.publishedQuizzes(STUDENT);

        assertEquals(1, list.size());
        assertNull(list.get(0).questions().get(0).choices().get(0).correct());
        verify(quizRepository, never()).findAll();
        verify(quizRepository, never()).findByTeacherIdOrderByCreatedAtDesc(STUDENT.id());
    }

    @Test
    void studentCannotUseTeacherOperations() {
        assertEquals(403, statusOf(assertThrows(ResponseStatusException.class, () -> service.myQuizzes(STUDENT))));
        assertEquals(403, statusOf(assertThrows(ResponseStatusException.class,
                () -> service.updateQuestion(STUDENT, 201L, input(1, 4)))));
        assertEquals(403, statusOf(assertThrows(ResponseStatusException.class, () -> service.deleteQuestion(STUDENT, 201L))));
        assertEquals(403, statusOf(assertThrows(ResponseStatusException.class, () -> service.publishQuiz(STUDENT, 100L))));
    }

    // ---------- the owner teacher ----------

    @Test
    void teacherSeesTheirOwnDraftWithTheAnswers() {
        when(quizRepository.findById(100L)).thenReturn(Optional.of(quiz(QuizStatus.DRAFT)));

        QuizDto dto = service.getQuiz(TEACHER_1, 100L);

        assertEquals("Explication 1", dto.questions().get(0).explanation());
        assertEquals(Boolean.TRUE, dto.questions().get(0).choices().get(0).correct());
    }

    @Test
    void teacherCannotSeeAnotherTeachersQuiz() {
        when(quizRepository.findById(100L)).thenReturn(Optional.of(quiz(QuizStatus.DRAFT)));

        assertEquals(403, statusOf(assertThrows(ResponseStatusException.class, () -> service.getQuiz(TEACHER_2, 100L))));
    }

    @Test
    void teacherCannotEditAnotherTeachersQuestion() {
        Quiz quiz = quiz(QuizStatus.DRAFT);
        when(questionRepository.findById(201L)).thenReturn(Optional.of(quiz.getQuestions().get(0)));

        assertEquals(403, statusOf(assertThrows(ResponseStatusException.class,
                () -> service.updateQuestion(TEACHER_2, 201L, input(1, 4)))));
    }

    // ---------- "questions are editable only in DRAFT" ----------

    @ParameterizedTest
    @EnumSource(value = QuizStatus.class, names = {"GENERATING", "PUBLISHED", "FAILED"})
    void cannotEditOrDeleteQuestionsOfAQuizThatIsNotADraft(QuizStatus status) {
        Quiz quiz = quiz(status);
        when(questionRepository.findById(201L)).thenReturn(Optional.of(quiz.getQuestions().get(0)));

        assertEquals(409, statusOf(assertThrows(ResponseStatusException.class,
                () -> service.updateQuestion(TEACHER_1, 201L, input(1, 4)))));
        assertEquals(409, statusOf(assertThrows(ResponseStatusException.class,
                () -> service.deleteQuestion(TEACHER_1, 201L))));
        assertEquals(2, quiz.getQuestions().size()); // nothing was removed
    }

    @Test
    void updateQuestionChangesTheContentAndKeepsTheChoiceIds() {
        Quiz quiz = quiz(QuizStatus.DRAFT);
        Question question = quiz.getQuestions().get(0);
        Long firstChoiceId = question.getChoices().get(0).getId();
        when(questionRepository.findById(201L)).thenReturn(Optional.of(question));
        when(questionRepository.save(question)).thenReturn(question);
        // the correct answer moves from choice 1 to choice 3
        QuestionInput input = new QuestionInput("Nouvelle question", "Nouvelle explication", List.of(
                new ChoiceInput("a", false), new ChoiceInput("b", false), new ChoiceInput("c", true), new ChoiceInput("d", false)));

        var result = service.updateQuestion(TEACHER_1, 201L, input);

        assertEquals("Nouvelle question", result.text());
        assertEquals(firstChoiceId, result.choices().get(0).id());
        assertEquals(Boolean.FALSE, result.choices().get(0).correct());
        assertEquals(Boolean.TRUE, result.choices().get(2).correct());
    }

    @Test
    void updateQuestionRejectsInvalidInput() {
        Quiz quiz = quiz(QuizStatus.DRAFT);
        when(questionRepository.findById(201L)).thenReturn(Optional.of(quiz.getQuestions().get(0)));

        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class,
                () -> service.updateQuestion(TEACHER_1, 201L, input(2, 4))))); // two correct answers
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class,
                () -> service.updateQuestion(TEACHER_1, 201L, input(0, 4))))); // no correct answer
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class,
                () -> service.updateQuestion(TEACHER_1, 201L, input(1, 3))))); // 3 choices
        assertEquals("Question 1", quiz.getQuestions().get(0).getText()); // untouched
    }

    @Test
    void deleteQuestionRenumbersTheOthers() {
        Quiz quiz = quiz(QuizStatus.DRAFT);
        when(questionRepository.findById(201L)).thenReturn(Optional.of(quiz.getQuestions().get(0)));

        assertTrue(service.deleteQuestion(TEACHER_1, 201L));

        assertEquals(1, quiz.getQuestions().size());
        assertEquals(1, quiz.getQuestions().get(0).getPosition()); // the former question 2 is now number 1
    }

    // ---------- "publish only from DRAFT" ----------

    @Test
    void publishMovesADraftToPublished() {
        Quiz quiz = quiz(QuizStatus.DRAFT);
        when(quizRepository.findById(100L)).thenReturn(Optional.of(quiz));

        QuizDto dto = service.publishQuiz(TEACHER_1, 100L);

        assertEquals(QuizStatus.PUBLISHED, dto.status());
        assertNotNull(quiz.getPublishedAt());
    }

    @ParameterizedTest
    @EnumSource(value = QuizStatus.class, names = {"GENERATING", "PUBLISHED", "FAILED"})
    void cannotPublishAQuizThatIsNotADraft(QuizStatus status) {
        when(quizRepository.findById(100L)).thenReturn(Optional.of(quiz(status)));

        assertEquals(409, statusOf(assertThrows(ResponseStatusException.class, () -> service.publishQuiz(TEACHER_1, 100L))));
    }

    @Test
    void cannotPublishAQuizWithoutQuestions() {
        Quiz quiz = quiz(QuizStatus.DRAFT);
        quiz.getQuestions().clear();
        when(quizRepository.findById(100L)).thenReturn(Optional.of(quiz));

        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.publishQuiz(TEACHER_1, 100L))));
        assertEquals(QuizStatus.DRAFT, quiz.getStatus());
    }

    @Test
    void cannotPublishAnotherTeachersQuiz() {
        when(quizRepository.findById(100L)).thenReturn(Optional.of(quiz(QuizStatus.DRAFT)));

        assertEquals(403, statusOf(assertThrows(ResponseStatusException.class, () -> service.publishQuiz(TEACHER_2, 100L))));
    }

    // ---------- the answer key (gRPC, used by attempt-service): PUBLISHED only ----------

    @Test
    void answerKeyOfAPublishedQuizHasTheCorrectChoices() {
        when(quizRepository.findById(100L)).thenReturn(Optional.of(quiz(QuizStatus.PUBLISHED)));

        AnswerKeyDto key = service.answerKey(100L);

        assertEquals(100L, key.quizId());
        assertEquals(1L, key.teacherId());
        assertEquals(2, key.questions().size());
        // in the test quiz the first choice of each question is the correct one
        key.questions().forEach(q -> assertEquals(Boolean.TRUE, q.choices().get(0).correct()));
        key.questions().forEach(q -> assertEquals(1L, q.choices().stream().filter(c -> Boolean.TRUE.equals(c.correct())).count()));
    }

    @ParameterizedTest
    @EnumSource(value = QuizStatus.class, names = {"GENERATING", "DRAFT", "FAILED"})
    void thereIsNoAnswerKeyForAQuizThatIsNotPublished(QuizStatus status) {
        when(quizRepository.findById(100L)).thenReturn(Optional.of(quiz(status)));

        assertEquals(404, statusOf(assertThrows(ResponseStatusException.class, () -> service.answerKey(100L))));
    }

    @Test
    void thereIsNoAnswerKeyForAnUnknownQuiz() {
        when(quizRepository.findById(999L)).thenReturn(Optional.empty());

        assertEquals(404, statusOf(assertThrows(ResponseStatusException.class, () -> service.answerKey(999L))));
    }
}
