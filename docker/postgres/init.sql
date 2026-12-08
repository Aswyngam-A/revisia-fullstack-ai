-- One database per service: a service never reads another service's database.
CREATE DATABASE user_db;
CREATE DATABASE course_db;
CREATE DATABASE quiz_db;
CREATE DATABASE attempt_db;
