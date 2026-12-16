CREATE TABLE personal_study_rooms (
    id BIGINT AUTO_INCREMENT NOT NULL PRIMARY KEY,
    created_at DATETIME NOT NULL,
    modified_at DATETIME NOT NULL,
    grade INT NOT NULL,
    class_no INT NULL,
    class_no_key INT GENERATED ALWAYS AS (IFNULL(class_no, 0)) STORED,
    room_key VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    floor INT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_personal_study_rooms_room_key UNIQUE(room_key),
    CONSTRAINT uk_personal_study_rooms_grade_class UNIQUE(grade, class_no_key)
);

INSERT INTO personal_study_rooms(created_at, modified_at, grade, class_no, room_key, name, floor, sort_order)
VALUES
    (NOW(), NOW(), 1, 1, 'CLASS_1_1', '1학년 1반', 2, 1),
    (NOW(), NOW(), 1, 2, 'CLASS_1_2', '1학년 2반', 2, 2),
    (NOW(), NOW(), 1, 3, 'CLASS_1_3', '1학년 3반', 2, 3),
    (NOW(), NOW(), 1, 4, 'CLASS_1_4', '1학년 4반', 3, 4),
    (NOW(), NOW(), 2, 1, 'CLASS_2_1', '2학년 1반', 3, 5),
    (NOW(), NOW(), 2, 2, 'CLASS_2_2', '2학년 2반', 3, 6),
    (NOW(), NOW(), 2, 3, 'CLASS_2_3', '2학년 3반', 3,7),
    (NOW(), NOW(), 2, 4, 'CLASS_2_4', '2학년 4반', 3, 8),
    (NOW(), NOW(), 3, NULL, 'GRADE_3', '3학년 심자실', 2, 9)
;