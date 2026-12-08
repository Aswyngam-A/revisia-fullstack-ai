CREATE TABLE attempts (
    id           BIGSERIAL PRIMARY KEY,
    quiz_id      BIGINT    NOT NULL, -- quiz-service's id: a plain number, no foreign key across databases
    student_id   BIGINT    NOT NULL, -- user-service's id: same
    score        INT       NOT NULL,
    max_score    INT       NOT NULL CHECK (max_score > 0),
    submitted_at TIMESTAMP NOT NULL DEFAULT now(),
    CHECK (score BETWEEN 0 AND max_score)
);

CREATE TABLE attempt_answers (
    id               BIGSERIAL PRIMARY KEY,
    attempt_id       BIGINT  NOT NULL REFERENCES attempts (id) ON DELETE CASCADE, -- same database: a real foreign key
    question_id      BIGINT  NOT NULL,     -- quiz-service's question id
    chosen_choice_id BIGINT,               -- null = the student left the question unanswered
    correct          BOOLEAN NOT NULL,
    UNIQUE (attempt_id, question_id)       -- one answer per question in an attempt
);

CREATE INDEX idx_attempts_quiz ON attempts (quiz_id);
CREATE INDEX idx_attempts_student ON attempts (student_id);
CREATE INDEX idx_answers_question ON attempt_answers (question_id);
