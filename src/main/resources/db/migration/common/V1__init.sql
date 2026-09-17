/* 외래 키 제약 조건으로 인한 순서 문제를 방지하기 위해 체크를 일시적으로 해제 */
SET FOREIGN_KEY_CHECKS = 0;

-- ==========================================
-- 1. 가장 기본이 되는 부모 테이블
-- ==========================================

-- ----------------------------
-- Table structure for table `user`
-- (V3: GUEST 추가 / V4: email 삭제, username/password NULL 허용 반영 완료)
-- ----------------------------
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
                        `id` bigint NOT NULL AUTO_INCREMENT,
                        `attendance_number` varchar(4) DEFAULT NULL,
                        `created_date` datetime(6) DEFAULT NULL,
                        `is_approved` bit(1) NOT NULL,
                        `is_lock` bit(1) NOT NULL,
                        `is_social` bit(1) NOT NULL,
                        `nickname` varchar(255) DEFAULT NULL,
                        `parent_phone_number` varchar(20) DEFAULT NULL,
                        `password` varchar(255) NULL, -- V4 반영: 초기 데이터 적재를 위해 NULL 허용
                        `role_type` enum('ADMIN','USER','GUEST') NOT NULL, -- V3 반영: GUEST 추가
                        `social_provider_type` enum('GOOGLE','NAVER') DEFAULT NULL,
                        `updated_date` datetime(6) DEFAULT NULL,
                        `username` varchar(255) NULL, -- V4 반영: 초기 데이터 적재를 위해 NULL 허용
                        PRIMARY KEY (`id`),
                        UNIQUE KEY `UKsb8bbouer5wak8vyiiy4pf2bx` (`username`),
                        UNIQUE KEY `UK8gvq195m3671ae2j1kckgxcq3` (`attendance_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- Table structure for table `classroom`
-- ----------------------------
DROP TABLE IF EXISTS `classroom`;
CREATE TABLE `classroom` (
                             `id` bigint NOT NULL AUTO_INCREMENT,
                             `name` varchar(100) NOT NULL,
                             `totalSeat` int NOT NULL,
                             PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- Table structure for table `instructor`
-- ----------------------------
DROP TABLE IF EXISTS `instructor`;
CREATE TABLE `instructor` (
                              `id` bigint NOT NULL AUTO_INCREMENT,
                              `name` varchar(255) NOT NULL,
                              PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- Table structure for table `subject`
-- ----------------------------
DROP TABLE IF EXISTS `subject`;
CREATE TABLE `subject` (
                           `id` bigint NOT NULL AUTO_INCREMENT,
                           `name` varchar(255) NOT NULL,
                           PRIMARY KEY (`id`),
                           UNIQUE KEY `UKp1jgir6qcpmqnxt4a8105wsot` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- Table structure for table `jwt_refresh_entity`
-- ----------------------------
DROP TABLE IF EXISTS `jwt_refresh_entity`;
CREATE TABLE `jwt_refresh_entity` (
                                      `id` bigint NOT NULL AUTO_INCREMENT,
                                      `created_date` datetime(6) DEFAULT NULL,
                                      `refresh` varchar(512) NOT NULL,
                                      `username` varchar(255) NOT NULL,
                                      PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


-- ==========================================
-- 2. 부모 테이블을 참조하는 중간 테이블
-- ==========================================

-- ----------------------------
-- Table structure for table `seat`
-- ----------------------------
DROP TABLE IF EXISTS `seat`;
CREATE TABLE `seat` (
                        `id` bigint NOT NULL AUTO_INCREMENT,
                        `seat_number` varchar(20) NOT NULL,
                        `classroom_id` bigint NOT NULL,
                        PRIMARY KEY (`id`),
                        UNIQUE KEY `uk_classroom_seat_number` (`classroom_id`,`seat_number`),
                        CONSTRAINT `FK8pamxltkteu8pqnncfqte0slp` FOREIGN KEY (`classroom_id`) REFERENCES `classroom` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- Table structure for table `lecture`
-- ----------------------------
DROP TABLE IF EXISTS `lecture`;
CREATE TABLE `lecture` (
                           `id` bigint NOT NULL AUTO_INCREMENT,
                           `createdDate` datetime(6) NOT NULL,
                           `endTime` datetime(6) DEFAULT NULL,
                           `reservationCloseAt` datetime(6) DEFAULT NULL,
                           `reservationOpenAt` datetime(6) DEFAULT NULL,
                           `startTime` datetime(6) DEFAULT NULL,
                           `classroom_id` bigint NOT NULL,
                           `instructor_id` bigint NOT NULL,
                           `subject_id` bigint NOT NULL,
                           PRIMARY KEY (`id`),
                           KEY `FK3b7chu6oi58bsb0soal6pj14x` (`classroom_id`),
                           KEY `FKs8081ofsfxqp1cfwo22jhv8vy` (`instructor_id`),
                           KEY `FKe4a1kd2dml7m5hr42aal7nvew` (`subject_id`),
                           CONSTRAINT `FK3b7chu6oi58bsb0soal6pj14x` FOREIGN KEY (`classroom_id`) REFERENCES `classroom` (`id`),
                           CONSTRAINT `FKe4a1kd2dml7m5hr42aal7nvew` FOREIGN KEY (`subject_id`) REFERENCES `subject` (`id`),
                           CONSTRAINT `FKs8081ofsfxqp1cfwo22jhv8vy` FOREIGN KEY (`instructor_id`) REFERENCES `instructor` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


-- ==========================================
-- 3. 가장 마지막에 생성되는 자식 테이블
-- ==========================================

-- ----------------------------
-- Table structure for table `blocked_seat`
-- (V2 반영: seat_number 컬럼 추가 완료)
-- ----------------------------
DROP TABLE IF EXISTS `blocked_seat`;
CREATE TABLE `blocked_seat` (
                                `id` bigint NOT NULL AUTO_INCREMENT,
                                `lecture_id` bigint NOT NULL,
                                `seat_id` bigint NOT NULL,
                                `seat_number` varchar(255) NOT NULL, -- V2 반영됨
                                PRIMARY KEY (`id`),
                                KEY `FKgfu5hf694mb1tjgsp1dtknrtq` (`lecture_id`),
                                KEY `FKw1bsysqdt3doeedam7lu9945` (`seat_id`),
                                CONSTRAINT `FKgfu5hf694mb1tjgsp1dtknrtq` FOREIGN KEY (`lecture_id`) REFERENCES `lecture` (`id`),
                                CONSTRAINT `FKw1bsysqdt3doeedam7lu9945` FOREIGN KEY (`seat_id`) REFERENCES `seat` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ----------------------------
-- Table structure for table `reservation`
-- ----------------------------
DROP TABLE IF EXISTS `reservation`;
CREATE TABLE `reservation` (
                               `id` bigint NOT NULL AUTO_INCREMENT,
                               `reservedAt` datetime(6) NOT NULL,
                               `lecture_id` bigint NOT NULL,
                               `seat_id` bigint NOT NULL,
                               `seat_number` varchar(255) NOT NULL,
                               `user_id` bigint NOT NULL,
                               PRIMARY KEY (`id`),
                               UNIQUE KEY `uk_lecture_seat` (`lecture_id`,`seat_id`),
                               UNIQUE KEY `uk_lecture_user` (`lecture_id`,`user_id`),
                               KEY `FKewd3sohjspqf2sjjvdcmcefpb` (`seat_id`),
                               KEY `FKm4oimk0l1757o9pwavorj6ljg` (`user_id`),
                               CONSTRAINT `FKe96rew92kqanai11068upynaj` FOREIGN KEY (`lecture_id`) REFERENCES `lecture` (`id`),
                               CONSTRAINT `FKewd3sohjspqf2sjjvdcmcefpb` FOREIGN KEY (`seat_id`) REFERENCES `seat` (`id`),
                               CONSTRAINT `FKm4oimk0l1757o9pwavorj6ljg` FOREIGN KEY (`user_id`) REFERENCES `user` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


SET FOREIGN_KEY_CHECKS = 1;