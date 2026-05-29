-- V2__seed_data.sql
-- Sample data for manual testing

INSERT INTO users (name, email, role, timezone) VALUES
    ('Alice Teacher', 'alice@undoschool.com', 'TEACHER', 'America/New_York'),
    ('Bob Teacher',   'bob@undoschool.com',   'TEACHER', 'Asia/Kolkata'),
    ('Carol Parent',  'carol@undoschool.com', 'PARENT',  'Europe/London'),
    ('Dave Parent',   'dave@undoschool.com',  'PARENT',  'Asia/Tokyo');

INSERT INTO courses (title, description, teacher_id) VALUES
    ('Python Coding',      'Learn Python from scratch',           1),
    ('Art Drawing Class',  'Creative drawing for kids',           2),
    ('Public Speaking',    'Build confidence and communication',  1),
    ('Minecraft Coding',   'Game-based coding with Minecraft',    2);
