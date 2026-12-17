ALTER TABLE project_rooms
    ADD COLUMN type VARCHAR(10) NOT NULL DEFAULT 'PROJECT',
    ADD COLUMN grade INT NULL,
    ADD COLUMN room INT NULL,
    ADD COLUMN room_key INT GENERATED ALWAYS AS (IFNULL(room, 0)) STORED;

ALTER TABLE project_rooms
    ADD CONSTRAINT uk_project_rooms_type_grade_room UNIQUE (type, grade, room_key);

INSERT INTO project_rooms (created_at, modified_at, name, floor, type, grade, room)
SELECT created_at, modified_at, name, floor, 'PERSONAL', grade, class_no
FROM personal_study_rooms
ORDER BY sort_order, id;

DROP TABLE personal_study_rooms;