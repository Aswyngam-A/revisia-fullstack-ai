CREATE TABLE courses (
    id               BIGSERIAL PRIMARY KEY,
    teacher_id       BIGINT       NOT NULL, -- id of a user in user-service: a plain number, no foreign key across databases
    title            VARCHAR(255) NOT NULL,
    pdf_path         VARCHAR(500) NOT NULL,
    extracted_text   TEXT         NOT NULL,
    cover_image_path VARCHAR(500),
    created_at       TIMESTAMP    NOT NULL DEFAULT now()
);
