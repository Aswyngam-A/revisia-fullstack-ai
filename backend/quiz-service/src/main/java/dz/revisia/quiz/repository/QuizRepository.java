package dz.revisia.quiz.repository;

import dz.revisia.quiz.entity.Quiz;
import dz.revisia.quiz.entity.QuizStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

    // Spring Data builds the SQL from the method name
    List<Quiz> findByTeacherIdOrderByCreatedAtDesc(Long teacherId);

    List<Quiz> findByStatusOrderByPublishedAtDesc(QuizStatus status);

    List<Quiz> findByStatus(QuizStatus status);
}
