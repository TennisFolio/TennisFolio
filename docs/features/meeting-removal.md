# Feature: Meeting 제거 및 Competition 직접 운영

## 1. Goal

Meeting과 참석·대기·불참 응답을 제거하고 클럽 Competition을 직접 운영한다.
상태는 `VERIFY`: 사용자 승인에 따라 링크 방문자의 공개 점수 저장을 구현했다. 생성 화면의 시각 재검증은 미완료다.

## 2. User Flow

클럽 운영진 → 클럽 대진표 생성 → 클럽원 선택/게스트 입력 → 대진 생성 → 경기 운영/결과 조회.
일반 Competition 생성과 기존 Competition 공개 URL은 유지한다.
기존 Meeting URL은 종료 안내와 클럽 목록/일반 대진표 링크를 표시하며 런타임 Meeting 조회를 하지 않는다.

## 3. Spec

- 일반/클럽 Meeting, 참석·대기·불참, 정원별 응답, 모집 마감/재개, 공개 응답 localStorage를 제거한다.
- 참가자는 운영진이 등록하고 공개 방문자는 대진표/결과를 조회하며 점수를 저장한다. 응답 기능은 Competition으로 이전하지 않는다.
- Competition은 nullable `clubId`, `startAt`으로 클럽 관계와 운영 일시를 보존한다.
- 클럽 생성은 `POST /api/competitions`에 `clubPublicId`, `startAt`, `participants`, `skillBalancedSchedule`을 추가한다.
- 참가자 입력은 `clubMemberId` 또는 게스트 `playerName`, `gender`, optional `skillTierId`다.
- 클럽원 이름/성별/실력은 서버에서 조회한다. 다른 클럽/비활성 회원, 중복 회원, 다른 클럽 등급과 클럽원 등급 위조를 거부한다.
- Entry는 회원 ID, 실력 등급 ID/이름/수치를 스냅샷으로 보존한다. 이후 회원/등급 변경은 과거 스냅샷을 바꾸지 않는다.
- 실력 기반 생성은 전원 유효한 클럽 등급을 요구하며 기존 알고리즘과 동성 복식 옵션을 사용한다.
- 생성 응답은 `publicId`, `editToken`만 반환한다. 일반 FE의 저장/사용 계약도 함께 변경한다.
- 클럽 대진표의 이름·참가자·경기 배정·코트·경기 상태 변경과 삭제는 활성 클럽의 현재 운영 계정만 가능하다. 이전 생성자, 토큰, 비밀번호로 우회할 수 없다.
- 점수 저장은 별도 공개 권한이다. 일반/클럽 Competition 모두 링크를 연 누구나 비로그인·편집 토큰 없이 `PATCH /api/competitions/{publicId}/games/{gameId}/score`를 호출할 수 있다. 삭제된 대진표·다른 대진표의 경기·0~99 범위 밖 점수는 거부한다. 기존 진행형 경기의 상태/점수 규칙은 유지한다.
- 클럽 대진표의 개인 소유권 claim과 관리 비밀번호 설정/로그인을 거부한다. 일반 Competition 권한은 유지한다.
- 운영진 목록은 `GET /api/clubs/{clubPublicId}/competitions`, 삭제는 `DELETE /api/competitions/{publicId}`를 사용한다.
- 클럽 삭제는 연결 Competition을 soft delete한다. 생성자 전용 기존 삭제 경로도 현재 운영 권한을 확인한다.
- 통계는 운영 일시 기준 Competition 수와 등록 Entry 건수다. 게임에 여러 번 나와도 Entry를 중복 집계하지 않는다.
- 회원 참여는 `clubMemberId`로 집계하며 활성 회원 참여율의 분자도 활성 회원으로 한정한다. 이름으로 연결하지 않는다.
- 삭제된 Competition, 미검증 과거 Entry는 참가 집계에서 제외한다. RSVP를 실제 참가/출석으로 바꾸지 않는다.
- 통계 DTO/UI는 `competitionCount`, `competitions`, `hasCompetitionHistory`, `registrationCount` 등의 명칭을 사용한다.
- 대시보드 상단 집계 안내는 정보 아이콘·제목으로 구분한다. PC에서는 상세 기준을 항상 표시하고, 720px 이하 모바일에서만 접이식으로 표시한다. 모바일 기본은 접힘이며, 펼치면 과거 참석 응답·회원 연결 미확인 기록 제외 기준을 읽을 수 있다.
- `clubMeeting` 응답은 `clubCompetition`으로 변경한다. 공용 성별은 `common.Gender`이며 MALE/FEMALE JSON·DB 값은 유지한다.
- Competition UI는 [디자인 시스템](../competition-design-system.md)과 `competition-theme.css` 변수를 따른다.

### 대시보드 집계 안내 모바일 개선 (2026-12-29)

- 승인: 사용자가 대시보드 첫 화면의 “운영 일시와 등록…” 안내가 일반 글로 표시되어 모바일에서 보기 좋지 않다고 지적하며 개선 요청.
- 구현: `DashboardStatisticsNote`에서 PC의 일반 안내와 모바일의 네이티브 `details/summary`를 표시한다. 사용자 후속 지시로 PC에서는 클릭 없이 상세를 항상 표시하며 펼침 화살표도 표시하지 않는다. 제목·본문은 공통 값을 사용한다. 통계 집계 로직은 변경하지 않는다.
- 범위 / 계획: `DashboardStatisticsNote.jsx`, `ClubDashboardPage.jsx`, `Club.css`의 안내 영역 수정 → 예시 데이터로 접힘·펼침 캡처 → 모바일·데스크톱 이미지 직접 확인.
- 검증: 실제 안내·KPI 컴포넌트와 현재 CSS를 정적 렌더링한 예시 화면. 후속 수정 후 375/720px에서 모바일 접힘·펼침, 721/1280px에서 PC 안내 상시 노출을 캡처했다. 경계 너비에서 표시 전환 및 문서 가로 넘침 없음 확인. 375px 모바일과 1280px PC 이미지를 직접 열어 확인했다. `qa-artifacts/dashboard-statistics-note-*.png`.
- 인계: 예시 화면 시각 확인 완료. 실제 로그인 페이지 전체 흐름은 미확인. 빌드·프론트 테스트는 프로젝트 규칙에 따라 생략, 테스트 코드 변경·커밋 없음.
- 커밋 준비: `fix/club-mobile-ui` 브랜치. 변경 JSX ESLint 오류 0(기존 `requestedMonth` hook 의존성 경고 1), `Club.css` 파싱·`git diff --check` 통과. 대시보드 진입 통합은 다음 작업으로 분리한다.

### 데이터 전환

- SQL: `src/main/resources/query/meeting-removal-migration.sql`. 자동 실행하지 않는다. 사용자 실행 보고 후 독립 QA에서 로컬 MariaDB `tennisfolio`의 스키마와 사후 정합성을 읽기 전용으로 확인했다. 운영 DB 적용 여부는 별도로 확인해야 한다.
- 외부 백업 복구 확인, 관계 충돌/고아 검출, 원본 보관 사본/건수 확인 → 스키마 확장 → 관계/운영 일시 이전 → 사후 검증 순서다.
- 기존 Competition ID, PUBLIC_ID, 게임/점수를 보존한다. 삭제된 클럽에 연결된 Competition에는 삭제 계약을 적용한다.
- 기존 Entry에는 attendanceId/memberId 연결이 없어 이름·순서로 추정하지 않는다. 이전 클럽 Entry는 `REGISTRATION_VERIFIED=0`으로 제외한다.
- 신규 등록은 `REGISTRATION_VERIFIED=1`이다. 제외 건수와 Competition 없는 보관 전용 Meeting 수를 SQL로 검증한다.
- RSVP는 Entry로 복사하지 않는다. 원본 Meeting/참석 테이블을 수정하거나 삭제하지 않고 보관한다.
- 실제 DB 적용, 테이블 삭제, 배포는 별도 승인 대상이다. 스키마/데이터 전환 전 신규 앱을 기존 운영 DB에 연결하지 않는다.

## 4. Design Review

- Application: `CompetitionCommandService`가 입력/권한 검증, 생성, 참가 스냅샷과 대진 저장을 조합한다.
- `ClubCompetitionParticipants`는 서버 참가 정보 정규화·검증과 실력 대진 입력 변환을 담당한다.
- `ClubCompetitionQueryService`는 운영진 권한과 직접 연결 목록을 조회한다. 컨트롤러는 API 계약을 담당한다.
- `CompetitionAdminAuthorizationService`가 클럽 운영 권한과 일반 편집 토큰 권한을 구분한다.
- `ClubDashboardQueryRepository`는 Competition/Entry를 직접 집계한다. Meeting 역조회와 RSVP 상태 의존성은 없다.
- UI는 클럽 목록/생성/참가자 선택을 연결하고 Meeting 메뉴·API·화면을 제거했다. 종료 안내 라우트만 남긴다.
- matching의 `ENTITY_DESIGN.md`는 저장소에 없으며 현재 entity/service와 승인된 이 문서를 근거로 구현했다.

## 5. Plan / Commit Units

- [x] 클럽 Competition 직접 생성과 권한 — 구현, 관련 서비스/MVC 테스트.
- [x] 클럽 대진표 UI와 참가자 선택/운영 연결 — 구현, 정적 문법/import 및 핵심 브라우저 생성·점수·결과 확인. 이후 공개 점수 저장 권한을 사용자 승인으로 변경했다.
- [x] 통계 및 데이터 전환 준비 — 직접 집계/DTO/UI/SQL 구현, JPA 테스트. 사용자 SQL 실행 후 로컬 DB 읽기 전용 사후 검증 통과.
- [x] Meeting 코드와 진입점 제거 — BE 패키지/전용 테스트 및 FE 운영 코드 제거, 공용 성별 이전, 종료 안내 구현.
- [ ] 독립 통합 검증 — 정적 검토/BE/API/핵심 브라우저 QA 수행. 공개 점수 저장 변경 및 생성 화면 스타일의 최종 브라우저 재검증 필요.

## 6. Development Validation / Final QA

Definition of Done: [개발 워크플로](../workflows/development-workflow.md).
QA 기준: [QA 체크리스트](../workflows/qa-checklist.md).
빌드, 프론트 테스트 작성/실행, 실제 DB 적용, 커밋/push는 수행하지 않았다.
프론트 테스트 파일은 지시대로 수정하지 않아 기존 Meeting 전용 테스트에 제거 파일 참조가 남아 있다.
독립 QA 결과는 아래 로그와 Findings를 따른다. 외부 백업 복구 및 이전 전 Competition PUBLIC_ID/전체 점수의 동일성은 비교 원본이 없어 확인하지 못했다.

## Session Handoff

- 상태 / phase: `VERIFY` / 독립 QA 후 사용자 승인으로 공개 점수 저장을 구현했다. 이전 조회 전용 전제의 QA-01은 변경된 요구사항으로 대체하며 시각 재검증은 미완료다.
- 사용자 요청: “이제 meeting을 없애는 것을 설계 개발 테스트 해볼까?” / “참석, 대기, 불참 응답도 없애”.
- 설계 승인: 새 브랜치 생성과 2번 세션 전체 설계 구현, 완료 후 3번 세션 테스트/문제 보고 지시로 본 설계 구현을 위임함. 동일 승인을 다시 요청하지 않는다.
- 검증 권한: 관련 BE 테스트, gstack 수동 브라우저 QA, 로컬 서버, 실제 DB 읽기 전용 조회. 조율 세션이 일회용 H2의 fixture 생성/삭제를 허용했다. FE 테스트 코드/실행, 별도 빌드, 실제 DB 쓰기/마이그레이션, 커밋/push는 금지.
- 작업 기준: `feat/remove-meeting`, 시작 HEAD `786c0d2`. 기존 `.gitignore`와 미추적 문서/QA/로컬 설정은 보존. 이번 변경은 미커밋 상태다.
- 변경: Competition/Entry/권한/클럽 목록/삭제, 클럽 UI, 대시보드, 공용 Gender, Meeting 운영 코드 제거, 전환 SQL 및 관련 BE 테스트.
- 데이터 전환 상세화: 과거 Entry의 확정 회원 연결이 없어 `REGISTRATION_VERIFIED`를 추가해 승인된 불명확 기록 제외 정책을 구현했다. 이름 매칭은 하지 않는다.
- 환경: 첫 재실행의 샌드박스 Gradle 다운로드 차단은 정식 실행 승인 절차 후 해결했다. 테스트 DB는 H2이며 실제 운영 DB는 건드리지 않았다.
- 완료: 관련 BE 재실행, 129개 FE 운영 파일 문법/import 정적 검사, 로컬 DB 사후 검증, 격리 H2 API 회귀와 핵심 사용자 흐름 브라우저 QA. 제품 코드는 수정하지 않았다.
- 남은 작업: 비운영자/익명 점수 저장 성공·결과/새로고침 반영과 관리 작업 차단을 최종 브라우저 재검증한다. 생성 화면 시각 QA 및 실제 운영 전환 증거도 보완한다.
- 검증 환경: 최신 BE `localhost:8081`(일회용 메모리 H2), 최신 FE `localhost:4173`. 기존 8080/IPv6 5173 서버는 구버전이라 제품 판정에서 제외했다. QA용 계정만 사용했으며 실사용자 인증정보를 가져오지 않았다.
- QA 서버 종료: 이 세션에서 시작한 8081/4173 서버는 검증 후 종료했다. 재개 시 H2 fixture를 다시 준비해야 하며 qa-artifacts의 publicId는 종료된 테스트 DB의 식별자다.
- 후속 사용자 보고: “일단 돌렸어 쿼리는 이제 qA만 하면돼?” — 로컬 DB 전환 결과는 확인했다. 다른 DB의 적용/외부 백업 복구까지 증명하지 않는다.
- 주의: 제거된 Meeting 전용 프론트 테스트는 수정 금지 범위에 따라 보존했다. 전체 FE 테스트 실행/정리는 추가 지시가 필요하다.
- 후속 수정 승인: 사용자가 “이런 실수가 안나오도록 qa에 내용 추가해주고 코드도 수정해줘”라고 요청해 QA-02 스타일과 공통 시각 QA 기준을 수정했다. 이후 “링크만 있어도 점수를 저장할 수 있게 해야지”라는 명시적 승인으로 점수 저장 권한을 공개한다. 관리 권한은 유지한다.

## Verification Log

| 범위 / 시나리오 | 명령 또는 절차 | 결과 |
|---|---|---|
| 1차 관련 BE | `rtk .\gradlew.bat test --tests '*Competition*Test' --tests '*ClubAccessServiceTest' --tests '*ClubDashboard*Test' --tests '*ClubCommandServiceTest'` | FAIL: 86건 중 1건, 활성 클럽 조회 추가에 따른 기존 mock 설정 불일치. 수정 후 다음 묶음에서 통과 |
| 클럽/Competition 회귀 | `rtk .\gradlew.bat test --tests '*Competition*Test' --tests '*Club*Test'` | PASS |
| 생성/권한/인증/알고리즘 | `rtk .\gradlew.bat test --tests '*Competition*Test' --tests '*Club*Test' --tests '*Auth*Test' --tests '*TennisMatchSchedulerTest'` | PASS: 최종 45개 suite, 205건 중 204 PASS / 1 SKIPPED / 실패 0. skip은 기존 `OAuthLoginServiceTest` |
| FE 운영 코드 | Babel parser 문법 검사와 상대 import 대상 존재 확인 | PASS: JS/JSX 129개, FE 테스트/빌드 아님 |
| 제거 잔여 참조 | BE `meeting.*`, Meeting repository/status 참조 및 FE Meeting API/import 검색 | PASS: 운영 참조 없음, 종료 안내 라우트와 미수정 FE 테스트는 의도적 보존 |
| 변경 공백 | `rtk git diff --check` | PASS |
| 개발 세션의 브라우저 QA / SQL 적용 / 빌드 / FE 테스트 | 당시 권한과 세션 역할에 따라 미실행 | SKIPPED; 독립 QA에서 후속 확인한 범위는 아래 행 참조 |
| SQL 실행 후속 보고 당시 | 사용자가 쿼리 실행 완료를 알림 | 사용자 실행 보고 시점에는 적용 대상/수치 미확인; 아래 독립 DB 검증으로 로컬 결과 확인 |
| 독립 BE 재실행 | `rtk .\gradlew.bat test --rerun-tasks --tests '*Competition*Test' --tests '*Club*Test' --tests '*Auth*Test' --tests '*TennisMatchSchedulerTest'` | PASS: 45 suite / 205건, 204 PASS·기존 OAuth 1 SKIPPED·실패 0. 최초 UP-TO-DATE 이후 실제 재실행. 이후 제품 코드 변경 없음 |
| 독립 정적 검사 | `rtk proxy node qa-artifacts/meeting-removal-static-check.cjs`, 운영 Meeting 참조 및 diff 검토, `rtk git diff --check` | PASS: 운영 JS/JSX 129개 문법·상대 import, 공백 오류 없음. FE 테스트나 빌드가 아님 |
| 로컬 DB 스키마 | `qa-artifacts/meeting-removal-db-check.jsh`, JDBC readOnly 연결·조회 후 rollback | PASS: 신규 컬럼 7개·인덱스 2개·REGISTRATION_VERIFIED NOT NULL DEFAULT 1 확인. 서버 전체 read_only=0이나 QA 연결은 readOnly=true. DDL/DML 미실행 |
| 로컬 DB 이전 사후 정합성 | 같은 스크립트; 원문 `qa-artifacts/meeting-removal-db-result.txt` | PASS: Meeting 원본/보관 18/18, 응답 94/94, 관계 불일치 0, 미검증 Entry 8, 보관전용 Meeting 15, 금지 회원 연결 0, 삭제클럽의 미삭제 대진 0, 보관본 연결 Competition 3건 모두 존재, 중복/고아 0 |
| 격리 H2 API 핵심 | `rtk proxy python -X utf8 qa-artifacts/meeting-removal-api-checks.py` | PASS: 생성 응답 두 식별자, 회원/게스트 실력 대진, 중복/등급누락/동성복식 실패, 비로그인·외부계정·토큰·비밀번호·claim 차단, 점수 6:2와 결과, 일반 생성/토큰 편집, Meeting API 404. JSON 결과는 qa-artifacts에 보관 |
| 격리 H2 권한/삭제 회귀 | `meeting-removal-regression.py`, `meeting-removal-final-api.py` | PASS: 운영자 교체 후 이전 생성자의 토큰·내경기 삭제 403, 현재 운영자 편집/삭제, 클럽삭제 연결 대진 404, 삭제 통계 제외, 다른 클럽 회원/등급 위조 거부, 일반 비밀번호/claim/소유자 편집 유지 |
| 통계 수치와 활동정지 | 같은 API 스크립트 | PASS: 6경기씩 2대진에서 회원 8건/게스트 4건. 회원 정지 후 활성분자/분모 3/3=100%, 과거 등록수 보존. QA 요청의 잘못된 status/INACTIVE와 claim 기대 200을 계약에 맞춰 memberStatus/SUSPENDED·204로 고쳐 재확인. 초기 QA 도구 실패는 제품 결함으로 계산하지 않음 |
| 브라우저 생성·실패 복구 | gstack CLI와 `meeting-removal-ui-02.json` | PASS: 회원 4+게스트 2 선택, 부족 인원/실력 누락 오류, 등급 선택 후 실력 대진 생성·관리 URL 이동. 모바일 생성 화면 캡처 |
| 브라우저 점수·결과·통계 | `meeting-removal-ui-03.json`, `meeting-removal-ui-04.json` 및 대응 `*-result.txt` | PASS: 6:3 자동 저장→결과 1/6·승점 반영, 월 통계 2대진·회원별 등록2. 결과 모바일 375px 가로 넘침 없음. 로딩 중 캡처는 완료 증거에서 제외 |
| 기존 URL·Meeting 종료 | `meeting-removal-ui-04.json` | PASS: 일반 `/manage`→`?view=manage`, 결과 조회, Meeting/클럽 Meeting 종료 안내와 복귀 링크. 종료 화면의 Meeting API 요청 0건 |
| 비운영자 화면 | `rtk proxy python -X utf8 qa-artifacts/meeting-removal-browser.py --batch qa-artifacts/meeting-removal-ui-06.json` 및 `*-result.txt` | FAIL QA-01: 점수 입력 활성·403 뒤 임시값 잔류. 새로고침 6점 복원. 생성 페이지는 권한 오류를 표시. 상세 모바일 폭 375/375 확인 |
| 브라우저 실행 환경·미완료 보충 | 설치된 gstack 실행 파일의 소스 탐색/시작 실패·세션 단절, 소스 CLI로 핵심 QA 수행 | BLOCKED: 이후 세션 재시작 timeout 반복으로 추가 재시도 중단. 클럽 상세의 생성 링크 클릭 연결, 일반 FE 폼의 새 생성·editToken 저장은 최종 브라우저 실행 미완료(정적/API만 통과) |
| 전환 보존의 한계 | 이전 전 DB 비교 원본/외부 백업 복구 기록 미제공 | BLOCKED: 기존 전체 PUBLIC_ID·게임/점수의 전환 전후 동일성, 실제 운영 DB 적용. 현재 로컬 스키마/관계 확인과 구분 |
| 금지 범위 | FE 테스트 작성/실행·독립 Gradle/npm 빌드·실제 DB 수정·마이그레이션·커밋/push | SKIPPED: 요청에 따라 미수행. BE 테스트/서버 실행의 의존 컴파일 외 별도 빌드 없음 |
| QA-02 후속 스타일 수정 | `rtk proxy node qa-artifacts/meeting-removal-static-check.cjs`, `rtk git diff --check` | PASS: JSX 운영 파일 129개 문법/상대 import·공백 검사. 이 변경은 생성 페이지/참가자 선택 컴포넌트/CSS와 QA 문서에 한정하며 기존 전체 기능 PASS를 재검증 결과로 재사용하지 않음 |
| QA-02 시각 재검증 시도 | Vite `localhost:4173`, gstack `club-create-visual.json`의 실제 페이지·메모리 fixture 미리보기 | BLOCKED: gstack 시작 timeout. 수정 후 모바일/데스크톱 이미지를 생성·직접 열람하지 못했으므로 시각 PASS를 주지 않음. 테스트/빌드는 실행하지 않음 |
| 공개 점수 저장 변경 후 BE 회귀 | `rtk .\gradlew.bat test --tests '*CompetitionGameCommandServiceTest' --tests '*CompetitionAdminAuthorizationServiceTest' --tests '*CompetitionRoutesTest' --tests '*CompetitionControllerTest'` | PASS: 5 suite / 44건, 실패·제외 0. 익명/다른 계정의 일반·클럽 점수 및 TB 저장, 잘못된 점수, 다른 대진표 경기·삭제 대진표 거부와 기존 관리 권한 검증. 최초 샌드박스 차단 후 실행 승인으로 재실행 |
| 공개 점수 저장 FE 계약 | 점수 PATCH에서 관리자 토큰 옵션 제거, 운영 JSX 문법/import 검사와 `rtk git diff --check` | PASS: 129개 파일 검사. FE 테스트·독립 빌드는 생략. 브라우저/실제 HTTP 저장은 이번 변경 후 재실행하지 않았으므로 이전 브라우저 결과와 구분 |

## Findings / 다음 개발 단계

### QA-01 — 공개 점수 저장으로 요구사항 변경 / 구현·BE 검증 완료

- 이전 QA 전제: 당시 문서의 운영진 전용 편집을 점수에도 적용해 조회 전용을 기대했다. 사용자가 비운영자 점수 입력이 의도라고 명확히 했으므로 이 기대값은 폐기한다.
- 재현: 클럽 대진표에 6:3 저장 → 다른 계정으로 `/competitions/{publicId}?view=score` 접속 → A팀 점수를 9로 입력 → 포커스 이동.
- 변경 전 재현: input의 readOnly=false·disabled=false. 자동 저장은 403과 “클럽 운영진만 관리할 수 있습니다.”를 표시하지만 임시 9점이 남았다. 새로고침하면 6점으로 돌아왔다.
- 영향: 공개 방문자가 편집 가능한 것으로 오인하고 저장 점수와 다른 화면을 본다. 서버 저장·권한 우회는 재현되지 않았다.
- 파일: `GameScoreEditor.jsx:22`, `CompetitionGameCard.jsx:156`, `CompetitionDetail.jsx:886` 및 `:980`의 무조건 점수 상태 변경/저장 흐름. HEAD에도 같은 입력 구조가 있어 이번 변경에서 새로 생긴 회귀라고 단정하지 않는다.
- 증거: `qa-artifacts/meeting-removal-ui-06-result.txt`, `qa-artifacts/meeting-removal-nonoperator-score-edit.png`. 375px 상세 가로 넘침은 없었다.
- 현재 구현: 점수 저장 메서드에서 관리 권한 검사를 제거하고 FE 점수 요청에서 관리자 토큰 헤더를 제거했다. 다른 관리 작업의 권한 검사는 유지한다. 새 기대값은 비로그인 점수 저장 200·재조회/결과 반영, 비운영자의 관리 작업은 401/403이다.

### 알려진 테스트 자산 잔여 / Low / 수정 권한 밖

- `src/tennisFolio/src/utils/meetingApi.test.mjs:5` 등의 기존 테스트가 삭제된 운영 파일을 읽는다. 해당 파일 부재는 정적으로 확인했으며 FE 테스트는 실행하지 않았다.
- FE 테스트 변경 금지에 따라 그대로 보존했다. 이후 테스트 정리 승인을 받은 개발 세션에서 제거 기능과 맞춘다.

### QA-02 — Medium / 클럽 생성 화면 스타일 누락 (후속 수정)

- 원인: 공통 제목 selector와 JSX 클래스 불일치, 패널 내부 여백/타이포그래피 누락, 일반 label의 grid 배치가 체크박스에도 적용됐다. 전역 reset으로 기본 제목 스타일까지 사라졌다.
- 수정: 공통 hero/section heading/error 스타일 연결, 설정·참가자 패널 여백, 일반 입력/옵션 label 분리, 회원 선택 카드·게스트 행·선택 요약·모바일 배치·포커스 스타일 보완. 기존 theme 변수만 사용하고 공통 Competition CSS는 변경하지 않았다.
- 재발 방지: `qa-checklist.md`에 이미지 직접 열람, reset/selector 일치, 제목·여백·체크박스·긴 이름/빈 상태·모바일/데스크톱 검증을 필수화했다. API/DOM 성공만으로 시각 PASS를 주지 않는다.
- 이전 생성·점수 기능 PASS는 스타일 통과 증거가 아니다. 후속 검증은 실제 컴포넌트와 미리보기 데이터로 시각 상태만 확인하며 API/권한 검증 결과를 새로 주장하지 않는다.
- 현재 판정: 스타일 구현·정적 검사 완료, 브라우저 시각 검증은 시작 timeout으로 BLOCKED. 정상 브라우저에서 모바일/데스크톱의 긴 이름·게스트·오류·빈 상태 및 일반 생성 화면을 직접 확인한 뒤 닫는다.
- 추가 사용자 요청 반영: 생성 검증/API 실패 메시지는 하단 제출 버튼 바로 위에만 표시하고 버튼의 aria-describedby로 연결했다. 초기 클럽 조회 오류는 별도 상태로 분리해 상단에 표시한다. QA에는 긴 폼 하단 제출 시 오류를 그 자리에서 확인하는 기준을 추가했다. 정적 문법/import·공백 검사만 수행하며 테스트/빌드는 생략한다.
- 옵션 문구 승인 반영: 클럽 생성 화면의 “동성 복식만 생성”을 “남복·여복만 생성”으로 변경하고 “남자 4명 또는 여자 4명으로만 경기를 구성해요.” 설명을 추가했다. 대진 생성 조건과 API 값은 동일하다.
