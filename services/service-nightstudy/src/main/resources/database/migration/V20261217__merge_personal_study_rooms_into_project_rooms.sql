ALTER TABLE project_rooms
    ADD COLUMN type VARCHAR(10) NOT NULL DEFAULT 'PROJECT',
    ADD COLUMN grade INT NULL,
    ADD COLUMN class_no INT NULL;

DROP INDEX name ON project_rooms;

ALTER TABLE project_rooms
    ADD CONSTRAINT uk_project_rooms_type_name UNIQUE (type, name);

ALTER TABLE project_rooms
    ADD CONSTRAINT uk_project_rooms_type_grade_class_no UNIQUE (type, grade, class_no);

INSERT INTO project_rooms (created_at, modified_at, name, floor, type, grade, class_no)
SELECT created_at, modified_at, name, floor, 'PERSONAL', grade, class_no
FROM personal_study_rooms
ORDER BY sort_order, id;

DROP TABLE personal_study_rooms;