CREATE TABLE quizzes (
    id             BIGSERIAL PRIMARY KEY,
    course_id      BIGINT       NOT NULL, -- course-service's id: a plain number, no foreign key across databases
    teacher_id     BIGINT       NOT NULL, -- user-service's id: same
    title          VARCHAR(255) NOT NULL,
    difficulty     VARCHAR(10)  NOT NULL CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    question_count INT          NOT NULL CHECK (question_count BETWEEN 5 AND 20),
    status         VARCHAR(12)  NOT NULL CHECK (status IN ('GENERATING', 'DRAFT', 'PUBLISHED', 'FAILED')),
    error_message  VARCHAR(500),          -- why the generation failed (status FAILED)
    created_at     TIMESTAMP    NOT NULL DEFAULT now(),
    published_at   TIMESTAMP
);

CREATE TABLE questions (
    id          BIGSERIAL PRIMARY KEY,
    quiz_id     BIGINT NOT NULL REFERENCES quizzes (id) ON DELETE CASCADE, -- same database: a real foreign key
    position    INT    NOT NULL,
    text        TEXT   NOT NULL,
    explanation TEXT   NOT NULL
);

CREATE TABLE choices (
    id          BIGSERIAL PRIMARY KEY,
    question_id BIGINT  NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    position    INT     NOT NULL,
    text        TEXT    NOT NULL,
    correct     BOOLEAN NOT NULL
);

CREATE INDEX idx_questions_quiz ON questions (quiz_id);
CREATE INDEX idx_choices_question ON choices (question_id);
CREATE INDEX idx_quizzes_teacher ON quizzes (teacher_id);
CREATE INDEX idx_quizzes_status ON quizzes (status);
