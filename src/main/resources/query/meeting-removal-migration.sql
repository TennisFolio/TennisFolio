-- MySQL 8 운영자 검토용. 이 파일은 자동 실행하지 않는다.
-- 적용 전 전체 DB 백업, 아래 사전 검증 결과 보관, 쓰기 중지와 롤백 계획을 승인받는다.
-- DDL은 MySQL에서 암묵적으로 COMMIT된다. DB에서 실행한 이력 확인 후 각 단계 1회 실행.
-- 원본 Meeting / RSVP 테이블은 삭제하거나 수정하지 않는다.

-- 1. 사전 검증: 연결 충돌 / 고아 관계는 모두 0이어야 한다.
SELECT COMPETITION_ID, COUNT(*) AS linked_meetings
FROM tb_meeting WHERE COMPETITION_ID IS NOT NULL
GROUP BY COMPETITION_ID HAVING COUNT(*) > 1;

SELECT m.MEETING_ID, m.COMPETITION_ID, m.CLUB_ID
FROM tb_meeting m
LEFT JOIN tb_competition c ON c.COMPETITION_ID = m.COMPETITION_ID
LEFT JOIN tb_club club ON club.CLUB_ID = m.CLUB_ID
WHERE m.COMPETITION_ID IS NOT NULL
  AND (c.COMPETITION_ID IS NULL OR (m.CLUB_ID IS NOT NULL AND club.CLUB_ID IS NULL));

-- 외부 백업 복구를 확인한 후 별도 보관 사본도 만든다. 고정 이름이 존재하면 중단하고 이력 확인.
CREATE TABLE archive_meeting_before_removal LIKE tb_meeting;
INSERT INTO archive_meeting_before_removal SELECT * FROM tb_meeting;
CREATE TABLE archive_meeting_attendance_before_removal LIKE tb_meeting_attendance;
INSERT INTO archive_meeting_attendance_before_removal SELECT * FROM tb_meeting_attendance;
SELECT (SELECT COUNT(*) FROM tb_meeting) AS original_meetings,
       (SELECT COUNT(*) FROM archive_meeting_before_removal) AS archived_meetings,
       (SELECT COUNT(*) FROM tb_meeting_attendance) AS original_responses,
       (SELECT COUNT(*) FROM archive_meeting_attendance_before_removal) AS archived_responses;

-- 2. 신구 앱 공존 중 쓰기를 허용하지 않는다. 먼저 스키마를 확장한다.
ALTER TABLE tb_competition ADD COLUMN CLUB_ID BIGINT NULL,
    ADD COLUMN START_AT DATETIME(6) NULL,
    ADD INDEX idx_competition_club_start (CLUB_ID, DEL_DT, START_AT);
ALTER TABLE tb_competition_entry ADD COLUMN CLUB_MEMBER_ID BIGINT NULL,
    ADD COLUMN SKILL_TIER_ID BIGINT NULL,
    ADD COLUMN SKILL_TIER_NAME VARCHAR(255) NULL,
    ADD COLUMN SKILL_LEVEL INT NULL,
    ADD COLUMN REGISTRATION_VERIFIED BIT NOT NULL DEFAULT 1,
    ADD INDEX idx_competition_entry_member (COMPETITION_ID, CLUB_MEMBER_ID);

-- 3. 기존 Competition 자체의 ID / PUBLIC_ID / 게임 / 점수는 변경하지 않는다.
START TRANSACTION;
UPDATE tb_competition c JOIN tb_meeting m ON m.COMPETITION_ID = c.COMPETITION_ID
SET c.CLUB_ID = m.CLUB_ID, c.START_AT = m.START_AT
WHERE m.CLUB_ID IS NOT NULL;

-- 클럽 삭제 계약을 적용한다. Meeting 취소/응답 상태는 Competition 상태로 변환하지 않는다.
-- 그 밖의 기존 Competition 공개 URL은 유지한다.
UPDATE tb_competition c JOIN tb_meeting m ON m.COMPETITION_ID = c.COMPETITION_ID
LEFT JOIN tb_club club ON club.CLUB_ID = m.CLUB_ID
SET c.DEL_DT = COALESCE(c.DEL_DT, m.DEL_DT, club.DEL_DT, CURRENT_TIMESTAMP(6))
WHERE m.CLUB_ID IS NOT NULL AND club.DEL_DT IS NOT NULL;

-- 기존 Entry에는 attendanceId/memberId 연결이 없으므로 이름·순서로 연결하지 않는다.
-- 기존 클럽 대진표 참가자는 전부 검증 대기로 제외한다. 새 앱의 신규 등록만 true이다.
-- RSVP ATTENDING / WAITING / NOT_ATTENDING 행은 Entry로 복사하지 않는다.
UPDATE tb_competition_entry e JOIN tb_competition c ON c.COMPETITION_ID = e.COMPETITION_ID
SET e.REGISTRATION_VERIFIED = 0 WHERE c.CLUB_ID IS NOT NULL;
COMMIT;

-- 4. 사후 검증. mismatch는 0, 제외 건수와 보관 전용 Meeting 수는 인계 기록에 남긴다.
SELECT COUNT(*) AS relationship_mismatches
FROM tb_meeting m JOIN tb_competition c ON c.COMPETITION_ID = m.COMPETITION_ID
WHERE m.CLUB_ID IS NOT NULL AND (NOT(c.CLUB_ID <=> m.CLUB_ID) OR NOT(c.START_AT <=> m.START_AT));
SELECT COUNT(*) AS unverified_historical_entries
FROM tb_competition_entry e JOIN tb_competition c ON c.COMPETITION_ID = e.COMPETITION_ID
WHERE c.CLUB_ID IS NOT NULL AND e.REGISTRATION_VERIFIED = 0;
SELECT COUNT(*) AS archive_only_meetings FROM tb_meeting WHERE COMPETITION_ID IS NULL;
SELECT COUNT(*) AS forbidden_unverified_member_links FROM tb_competition_entry
WHERE REGISTRATION_VERIFIED = 0 AND CLUB_MEMBER_ID IS NOT NULL;

-- 운영진 탈퇴 뒤 토큰/생성자/비밀번호 편집이 403인지 앱 검증 후 신규 버전을 전환한다.
-- 원본과 archive 테이블의 DROP / 실제 데이터 적용은 이 기능 개발에 포함하지 않는다.
