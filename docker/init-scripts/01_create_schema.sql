-- gvenzl/oracle-free runs *.sql init scripts as SYS connected to the CDB
-- root, not the ORACLE_DATABASE pluggable database — and as SYS, not as the
-- app user. Without both lines below, every object here would end up owned
-- by SYS inside the root container instead of ACADEMY inside academydb.
-- Keep ACADEMY/academydb in sync with APP_USER/ORACLE_DATABASE in
-- docker-compose.yml.
ALTER SESSION SET CONTAINER = academydb;
ALTER SESSION SET CURRENT_SCHEMA = ACADEMY;

-- 1. Criação das Tabelas (Estrutura)

-- Tabela de Categorias
CREATE TABLE categories (
    category_id NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR2(100) NOT NULL,
    description VARCHAR2(500)
);

-- Tabela de Professores
CREATE TABLE teachers (
    teacher_id NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR2(100) NOT NULL,
    email VARCHAR2(100) UNIQUE NOT NULL,
    mentor_id NUMBER,
    CONSTRAINT fk_mentor FOREIGN KEY (mentor_id) REFERENCES teachers(teacher_id)
);

-- Tabela de Cursos
CREATE TABLE courses (
    course_id NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title VARCHAR2(200) NOT NULL,
    description VARCHAR2(1000),
    category_id NUMBER NOT NULL,
    CONSTRAINT fk_course_category FOREIGN KEY (category_id) REFERENCES categories(category_id)
);

-- Tabela de Alunos
CREATE TABLE students (
    student_id NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR2(100) NOT NULL,
    email VARCHAR2(100) UNIQUE NOT NULL
);

-- Tabela de Associação: Cursos e Professores (Muitos para Muitos)
CREATE TABLE course_teachers (
    course_id NUMBER NOT NULL,
    teacher_id NUMBER NOT NULL,
    PRIMARY KEY (course_id, teacher_id),
    CONSTRAINT fk_ct_course FOREIGN KEY (course_id) REFERENCES courses(course_id),
    CONSTRAINT fk_ct_teacher FOREIGN KEY (teacher_id) REFERENCES teachers(teacher_id)
);

-- Tabela de Matrículas
CREATE TABLE enrollments (
    enrollment_id NUMBER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id NUMBER NOT NULL,
    course_id NUMBER NOT NULL,
    enrollment_date DATE DEFAULT SYSDATE,
    status VARCHAR2(20) DEFAULT 'ACTIVE',
    CONSTRAINT chk_enroll_status CHECK (status IN ('ACTIVE', 'COMPLETED', 'DROPPED')),
    CONSTRAINT fk_enroll_student FOREIGN KEY (student_id) REFERENCES students(student_id),
    CONSTRAINT fk_enroll_course FOREIGN KEY (course_id) REFERENCES courses(course_id)
);

-- 2. Inserção de Dados Fictícios

-- Categorias
INSERT INTO categories (name, description) VALUES ('Programação', 'Cursos de desenvolvimento de software e linguagens de programação');
INSERT INTO categories (name, description) VALUES ('Banco de Dados', 'Cursos sobre modelagem e administração de dados');
INSERT INTO categories (name, description) VALUES ('Gestão', 'Cursos focados em liderança e metodologias ágeis');

-- Professores (Com relacionamento de mentoria)
-- Inserindo primeiro os mentores
INSERT INTO teachers (name, email, mentor_id) VALUES ('Ada Lovelace', 'ada.lovelace@academy.com', NULL);
INSERT INTO teachers (name, email, mentor_id) VALUES ('Edgar Codd', 'edgar.codd@academy.com', NULL);
-- Inserindo professores sendo mentorados
INSERT INTO teachers (name, email, mentor_id) VALUES ('Alan Turing', 'alan.turing@academy.com', 1);
INSERT INTO teachers (name, email, mentor_id) VALUES ('Donald Chamberlin', 'donald.chamberlin@academy.com', 2);

-- Cursos
INSERT INTO courses (title, description, category_id) VALUES ('Java para Iniciantes', 'Aprenda os conceitos básicos do Java', 1);
INSERT INTO courses (title, description, category_id) VALUES ('Arquitetura de Software', 'Projetando sistemas escaláveis', 1);
INSERT INTO courses (title, description, category_id) VALUES ('Modelagem Relacional', 'Entenda como organizar dados em tabelas', 2);
INSERT INTO courses (title, description, category_id) VALUES ('Scrum Master', 'Guia prático para metodologias ágeis', 3);

-- Alunos
INSERT INTO students (name, email) VALUES ('Carlos Silva', 'carlos.silva@aluno.com');
INSERT INTO students (name, email) VALUES ('Maria Oliveira', 'maria.oliveira@aluno.com');
INSERT INTO students (name, email) VALUES ('João Souza', 'joao.souza@aluno.com');
INSERT INTO students (name, email) VALUES ('Ana Costa', 'ana.costa@aluno.com');

-- Associação Curso x Professores
INSERT INTO course_teachers (course_id, teacher_id) VALUES (1, 1); -- Ada ensina Java
INSERT INTO course_teachers (course_id, teacher_id) VALUES (1, 3); -- Alan auxilia em Java
INSERT INTO course_teachers (course_id, teacher_id) VALUES (2, 1); -- Ada ensina Arquitetura
INSERT INTO course_teachers (course_id, teacher_id) VALUES (3, 2); -- Edgar ensina Modelagem
INSERT INTO course_teachers (course_id, teacher_id) VALUES (3, 4); -- Donald ensina Modelagem

-- Matrículas
INSERT INTO enrollments (student_id, course_id, status) VALUES (1, 1, 'ACTIVE');
INSERT INTO enrollments (student_id, course_id, status) VALUES (1, 3, 'ACTIVE');
INSERT INTO enrollments (student_id, course_id, status) VALUES (2, 1, 'COMPLETED');
INSERT INTO enrollments (student_id, course_id, status) VALUES (3, 2, 'ACTIVE');
INSERT INTO enrollments (student_id, course_id, status) VALUES (4, 4, 'DROPPED');

COMMIT;
