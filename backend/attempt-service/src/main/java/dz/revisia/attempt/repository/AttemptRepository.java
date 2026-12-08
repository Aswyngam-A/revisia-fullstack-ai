package dz.revisia.attempt.repository;

import dz.revisia.attempt.entity.Attempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {

    // filtering on student_id in the query itself: someone else's attempt is simply "not found"
    Optional<Attempt> findByIdAndStudentId(Long id, Long studentId);

    long countByQuizId(Long quizId);

    // null when there is no attempt
    @Query("select avg(a.score) from Attempt a where a.quizId = :quizId")
    Double averageScore(Long quizId);

    // one line per question: how many attempts, how many of them missed it (computed by the database)
    @Query("""
            select new dz.revisia.attempt.repository.QuestionStats(
                   an.questionId, count(an), sum(case when an.correct = false then 1L else 0L end))
            from AttemptAnswer an where an.attempt.quizId = :quizId group by an.questionId""")
    List<QuestionStats> questionStats(Long quizId);
}
