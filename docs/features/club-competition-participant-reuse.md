# Feature: 클럽 대진표 참가자 선택 및 이전 명단 재사용

## 1. Goal

로그인한 클럽 운영진이 회원을 검색·일괄 선택하고, 이전 대진표의 회원 명단을 불러와 새 Competition을 만든다.
기존 게스트 입력과 생성 규칙을 재사용한다. Plan 1~3과 최근 10개 페이지 조회를 구현했고 관련 백엔드 테스트 29개·프론트 빌드가 통과했다. 브라우저 동작/시각 검증은 대기다.

## 2. 현재 구현 확인

2026-12-16 구현 전 체크아웃 소스의 정적 확인 결과다. Plan 1 이후 변경은 아래 이력에 기록한다. 실행 화면·운영 배포 버전은 확인하지 않았다.

| 요청 항목 | 현재 코드 | 이번 설계 |
|---|---|---|
| 1. 전체 선택·해제, 이름 검색 | 개별 체크박스만 존재. 회원 검색 API는 있으나 이 화면에서 사용하지 않음 | 검색 및 검색 결과 일괄 선택·해제 추가 |
| 2. 지난 대진표 참석자 불러오기 | 클럽 대진표 목록 API와 Entry 회원 ID 스냅샷은 존재. 불러오기 UI/API 없음 | 운영진 전용 조회와 선택 적용 추가 |
| 3. 선택 인원과 성별 구성 | 총 선택 인원, 각 회원/게스트 성별 표시 구현. 남/여 합계는 없음 | 현재 총원 표시 재사용. 성별 합계는 후속 보완 |
| 4. 코트 수에 필요한 인원 안내 | 제출 시 `참가자 수 >= 코트 수 × 4`, 최대 40명 검사. 사전 충족 안내는 없음 | 기존 제출 검증 유지. 실시간 안내는 후속 보완 |
| 5. 일회성 게스트 | 이름·성별·선택적 실력 등급 입력/삭제와 생성 요청 구현 | 재사용. 정회원 등록 없이 Entry에 저장 |

근거: FE `src/tennisFolio/src/page/club/ClubCompetitionCreatePage.jsx`, `src/tennisFolio/src/components/competition/ClubParticipantSelector.jsx`, `src/tennisFolio/src/utils/clubApi.js`.
BE `club/service/ClubQueryService.java`, `club/service/ClubCompetitionQueryService.java`, `matching/service/ClubCompetitionParticipants.java`는 `src/main/java/com/tennisfolio/Tennisfolio/` 기준이다.
`CompetitionEntry`는 `clubMemberId`, 실력 스냅샷, `registrationVerified`를 보유하지만 공개 `CompetitionEntryResponse`에는 회원 ID가 없다.
과거 Meeting 기반 문서보다 현재 코드와 [Meeting 제거 설계](meeting-removal.md)를 우선한다. `matching/ENTITY_DESIGN.md`는 현재 저장소에 없다.

## 3. User Flow / Spec

로그인 → 클럽 대진표 생성 → 회원 검색·선택 또는 이전 명단 미리보기·적용 → 게스트 조정 → 기존 생성 API → 관리 화면.
클럽 운영진은 현재 `ClubAccount` 연결을 가진 OWNER/ADMIN이다. 명단의 `ClubMember` 자체에는 로그인 계정이 필요하지 않다.

### 이름 검색·일괄 선택

- 이미 조회한 활성 회원 목록을 이름으로 필터링한다. 앞뒤 공백 제거, 영문 대소문자 무시, 부분 일치; 초성 검색은 제외한다.
- 검색어는 표시 목록만 바꾼다. 검색 결과 밖의 선택, 게스트, 경기 설정은 유지한다. 이름이 같아도 회원 ID로 구분한다.
- 검색어가 없을 때 버튼은 `전체 선택`/`전체 해제`, 있을 때는 `검색 결과 선택`/`검색 결과 해제`로 표시한다.
- 선택은 표시된 회원 ID와 기존 선택의 합집합, 해제는 표시된 ID만 제거한다. 게스트는 일괄 선택·해제 대상이 아니다.
- 총원은 검색 결과 수가 아닌 전체 선택 회원 수 + 게스트 행 수다. 검색 결과 0건과 활성 회원 0명 안내를 구분한다.
- 검색어 초기화 버튼을 제공하고 각 버튼은 form 제출을 유발하지 않는다. 결과 0건·처리 중에는 해당 버튼을 비활성화한다.
- 40명을 넘겨도 회원을 임의로 잘라 선택하지 않는다. 현재 총원과 최대 인원 초과 안내를 표시하고 기존 제출 검사로 생성을 차단한다.

### 이전 대진표 회원 불러오기 — 권장 초안 정책

- 사용자가 `이전 명단 불러오기`를 누르면 전용 후보 목록 API의 첫 페이지를 조회한다. 숨은 자동 선택은 하지 않는다.
- 같은 클럽의 삭제되지 않은 FIXED_SCHEDULE만 서버에서 생성일 내림차순/ID 내림차순으로 10개씩 조회한다. 이름·운영일·인원을 표시한다. 일반 클럽 목록의 운영일/월별 표시는 유지한다.
- 후보가 더 있으면 `이전 대진표 더 보기`로 다음 10개를 추가한다. 원본 선택·미리보기·회원/게스트 입력을 유지하고 중복 클릭을 차단한다. 추가 조회 실패 시 기존 후보를 유지하며 같은 페이지를 재시도한다. 재개방 시 첫 페이지부터 조회한다.
- 여기서 이전은 **이미 생성된 대진표**를 뜻한다. 미래 운영일의 대진표도 선택 가능하며 실제 개최·출석 이력으로 표현하지 않는다.
- 사용자가 원본을 선택하면 재사용 가능한 회원 수와 제외 내역을 미리 본다. `회원 선택 교체`를 눌러야 현재 회원 선택을 교체한다.
- 원본의 검증된(`registrationVerified=true`) ACTIVE Entry 중 현재 같은 클럽의 ACTIVE 회원 ID만 중복 제거해 가져온다.
- 현재 이름·성별·실력은 현재 회원 목록을 사용한다. 과거 이름/등급 스냅샷을 새 회원 정보로 덮어쓰거나 이름으로 회원을 추정하지 않는다.
- 과거 게스트는 자동 복사하지 않는다. 현재 입력한 게스트와 경기 설정·운영일·대회 이름은 그대로 유지한다.
- 정지·탈퇴·삭제·타 클럽 회원과 미검증 기록은 제외한다. 원본에서 INACTIVE인 Entry도 제외한다. 제외 수만 알리고 제외자의 개인정보는 반환하지 않는다.
- 적용 가능한 회원이 0명이면 적용 버튼을 비활성화하고 기존 선택을 보존한다. 목록 0건·조회 실패·취소도 기존 입력을 보존한다.
- 선택 교체가 총원 40명을 초과하면 적용 전에 경고하고 적용을 막는다. 기존 입력을 잃지 않도록 회원 또는 게스트를 줄인 뒤 재시도하게 한다.
- 미리보기 중 다른 원본 선택/클럽 변경/화면 이탈 시 이전 응답을 폐기한다. 적용 시점에는 최신 회원 목록을 재조회해 활성 회원과 표시 정보를 갱신한다.
- 재조회 실패 시 적용하지 않는다. 적용 직후에도 회원 상태는 바뀔 수 있으므로 생성 시 서버의 기존 활성 회원·실력 검증이 최종 기준이다.

범위 밖: RSVP·출석 관리, 전체 경기/점수 복사, 조건 복사, 게스트 자동 회원 등록, 일반 대진표의 회원 선택, 알고리즘·DB 스키마 변경.

## 4. Design Review

### 책임과 API 계약

- 활성 회원은 기존 `GET /api/clubs/{clubPublicId}/members`를 재사용한다. 일반 클럽 목록용 `GET /api/clubs/{clubPublicId}/competitions`는 변경하지 않는다.
- 후보 목록은 신규 `GET /api/clubs/{clubPublicId}/competitions/reuse-candidates?page=0`을 사용한다. 응답은 `ResponseDTO` 안의 `competitions`, `hasNext`, `page`다. 페이지는 0부터, 크기는 서버에서 10으로 고정한다. 음수 페이지는 400, 권한은 기존 운영진 조회와 동일하다.
- Repository는 `Slice<Competition>`과 `PageRequest`로 다음 페이지 존재를 확인한다. 전체 건수 조회나 전체 대진표 로딩을 하지 않는다. 페이지 사이 데이터 추가/삭제에 따른 목록 변화는 허용하며 FE는 publicId 중복을 제거한다.
- 신규 `GET /api/clubs/{clubPublicId}/competitions/{competitionPublicId}/reusable-participants`는 `ResponseDTO`로 감싼 조회 응답을 반환한다.
- 응답: `competitionPublicId`, `memberIds`(중복 없는 현재 활성 회원 ID), `excludedCounts`(`unverified`, `inactiveEntry`, `guest`, `unavailableMember`). 제외 분류는 나열한 순서로 상호 배타적으로 적용한다.
- `memberIds`는 원본 Entry ID 오름차순의 첫 등장 순서를 유지한다. 적용 가능 수는 배열 길이로 계산하며 회원 개인정보·토큰·점수는 응답하지 않는다.
- 정상/적용 가능 회원 0명은 200, 비로그인 401, 클럽 운영진 아님 403, 삭제 클럽·삭제/부재/타 클럽 원본·비고정 대진 원본은 404다.
- `ClubCompetitionController`는 경로와 인증 사용자 추출만, `ClubCompetitionQueryService`는 권한 확인 → 원본 확인 → 참가 기록 조회 → 활성 회원 매핑 → 응답 조합을 맡는다.
- 의미 있는 조회/분류 단계는 private 메서드로 분리한다. `ClubAccessService.requireOperator`를 먼저 호출하고 원본 `clubId`를 비교한 뒤 Entry를 조회한다.
- `CompetitionRepository.findByPublicIdAndDeletedAtIsNull`, `CompetitionEntryRepository.findByCompetitionIdOrderByIdAsc`, `ClubMemberRepository`의 기존 활성 회원 목록 조회를 재사용한다. 회원을 일괄 로드해 ID 집합으로 비교하며 Entry마다 조회하지 않는다.
- 생성은 기존 `POST /api/competitions`의 `clubPublicId`, `participants`, `startAt` 계약을 유지한다. 응답도 기존 `publicId`, `editToken`만 유지한다.
- Entity·DB 마이그레이션·과거 스냅샷 수정은 없다. 원본 대진표의 명단/경기/점수와 일반 생성 경로는 변경하지 않는다.

### Frontend 책임

- `ClubCompetitionCreatePage.jsx`: 조회·선택 ID·게스트·원본 선택/적용·오류 상태와 기존 생성 요청을 조합한다.
- 기존 `ClubParticipantSelector.jsx`: 검색·선택 UI와 기존 게스트 입력/총원 표시를 담당한다. 사용처는 이 페이지 한 곳이다.
- 신규 `src/tennisFolio/src/components/competition/club-create/PreviousCompetitionParticipantsPanel.jsx`: 원본 목록·제외 안내·적용/취소 UI를 담당한다.
- 같은 폴더의 `participantSelectionUtils.js`: 이름 필터, 선택 ID 합집합/차집합, 적용 시 활성 ID 정규화만 맡는다.
- 신규 `src/tennisFolio/src/hooks/useClubCompetitionParticipantReuse.js`: 원본 조회·미리보기·요청 취소 상태를 관리해 페이지의 비대화를 피한다.
- `clubApi.js`에 신규 조회 함수를 추가한다. 스타일은 기존 `ClubCompetitionCreatePage.css`와 [Competition 디자인 시스템](../competition-design-system.md), `competition-theme.css` 변수를 사용한다.
- 키보드로 검색·체크·미리보기·적용 가능해야 한다. 결과 수/적용 상태는 status, 조회 오류는 alert로 안내하고 360px 화면에서 목록과 버튼이 넘치지 않게 한다.

### 대안 검토

- 권장: 회원 검색은 클라이언트, 이전 명단은 권한 있는 API. 현재 전체 활성 명단을 이미 조회하므로 검색 요청 경쟁 없이 선택을 보존할 수 있다.
- 서버 검색 재사용은 대규모/페이지 단위 명단이 필요할 때 검토한다. 지금 적용하면 검색 밖 선택을 위한 별도 캐시가 필요하다.
- 공개 참가자 응답 확장은 회원 ID 노출 범위를 넓히므로 채택하지 않는다. 운영진 전용 API로 기능 경계를 유지한다.

## 5. Plan / Commit Units

Java 경로 접두사는 `src/main/java/com/tennisfolio/Tennisfolio/`, FE는 `src/tennisFolio/src/`다. 커밋명은 구현 단위 제안이며 자동 커밋하지 않는다.

- [x] Plan 1 `feat: improve club participant selection` — 구현 완료, 실행/시각 검증 대기
  - 구현: FE `components/competition/ClubParticipantSelector.jsx`, `page/club/ClubCompetitionCreatePage.jsx`와 CSS, 신규 `components/competition/club-create/participantSelectionUtils.js`; 검색·결과 선택/해제·초과 안내.
  - 검증: 검색 밖 선택/게스트 보존, 중복 선택 방지, 0건, 40명 경계, 2코트 7/8명 생성 검사와 모바일/데스크톱 수동 확인. FE 테스트 코드/테스트·빌드는 요청 시에만 수행한다.
- [x] Plan 2 `feat: query reusable club competition participants` — 구현 완료, 관련 백엔드 테스트 통과
  - 구현: BE `club/api/ClubCompetitionController.java`, `club/service/ClubCompetitionQueryService.java`, 신규 `club/dto/ClubReusableParticipantsResponse.java`의 운영진 전용 조회.
  - 테스트: `src/test/java/com/tennisfolio/Tennisfolio/` 아래 신규 `club/service/ClubCompetitionQueryServiceTest.java`와 기존 `club/api/ClubCompetitionRoutesTest.java`에서 권한·타 클럽/삭제/비고정 원본·ID 중복·게스트/미검증/비활성 제외·이름 변경 후 ID 유지·빈 결과 200을 검증한다.
  - 검증 명령(실행 허용 시): `rtk .\gradlew.bat test --tests com.tennisfolio.Tennisfolio.club.service.ClubCompetitionQueryServiceTest --tests com.tennisfolio.Tennisfolio.club.api.ClubCompetitionRoutesTest`; 기대: 관련 테스트 통과.
- [x] Plan 3 `feat: integrate previous club participant selection` — 구현·정적 검사 완료, 실행/시각 검증 대기
  - 구현: FE `utils/clubApi.js`, 신규 패널·hook, 생성 페이지의 미리보기·선택 교체 연동.
  - 검증: 원본 변경 응답 경쟁·재조회 실패·입력 보존·게스트 유지·40명 초과·명단 적용 후 생성, 10개 단위 추가·재시도·선택 유지·닫기 후 응답 무시를 수동 확인. FE 테스트/빌드는 별도 허용 시 수행한다.

## 6. Development Validation / 7. Final QA

공통 [개발 워크플로](../workflows/development-workflow.md), [QA 기준](../workflows/qa-checklist.md), [커밋 기준](../workflows/commit-guide.md)을 따른다.
인수 기준: 검색 중 선택 보존, 안전한 선택 교체, 활성 회원 ID 재사용, 게스트 미복사/현재 게스트 유지, 원본 불변, 기존 생성 검증 및 권한 유지.
실행 검증은 별도로 기록한다. Plan 1은 구현과 정적 검토를 완료했으며 화면 동작·테스트 통과를 주장하지 않는다.

## 8. Change Log / Session Handoff

- 2026-12-16: 사용자 요청에 따라 기존 3·4·5번 구현 수준을 확인하고 1·2번 중심 설계/plan 초안 작성.
- Plan 1 후속 UI 조정: 사용자 요청에 따라 검색어 지우기를 입력창 내부 × 버튼으로, 선택/해제를 높이 30px 보조 버튼으로 축소했다. 클럽 대진표 목록도 보기/삭제를 작은 우측 작업 영역으로 묶고 삭제 강조를 줄였다. 모바일에서는 작업 영역만 오른쪽 정렬된 다음 줄로 배치한다. 화면 검증은 대기 상태다.
- 게스트 UI 후속 조정: 제목 옆 작은 추가 버튼과 인원 표시, 데스크톱 한 줄 입력, 모바일 이름/나머지 항목 두 줄 배치로 통일했다. 입력 높이 36px, 삭제는 작은 × 버튼이며 기존 입력·삭제 동작은 유지한다. 실행/시각 검증은 대기다.
- 상태 / 현재 phase: `VERIFY` / Plan 1~3 및 페이지 조회 구현, 백엔드 29개 테스트·프론트 빌드·변경 FE ESLint 통과. 브라우저 화면/동작은 미검증이다. Plan 1만 `1cc744e`로 커밋됐다.
- 작업 기준: `feat/club-participant-selection`, 기준 HEAD `1cc744e`. 기존 `.gitignore` 수정과 무관한 미추적 파일은 보존했다.
- 검증 권한: 사용자 “커밋하고 푸시해도 되는지 확인해줘”에 따라 관련 백엔드 테스트 3개 클래스와 프론트 빌드·정적 검사를 실행했다. 실제 커밋/push는 실행하지 않았다. FE 테스트 코드는 작성하지 않았다.
- 완료 / 남은 작업: 구현 및 백엔드·빌드 검증 완료. 사용자 “커밋해줘 일단”에 따라 Plan 2·3과 최근 10개 조회의 최신 관련 파일 전체를 커밋 대상으로 정리한다. 브라우저 동작/시각 검증은 남았다.
- 미해결 판단: 차단 사항 없음. 검색 결과 단위 일괄 선택, 기존 선택 교체, 과거 게스트 미복사는 권장 초안 정책으로 검토 가능하다.
- 다음 행동: 최신 staged 목록·결과·메시지를 제시해 최종 확인받은 뒤 커밋한다. 기존 무관 파일은 제외하며 push하지 않는다. 원격 fetch는 접근 제한 후 사용자 중단으로 최신 원격 비교를 완료하지 못했다.
- 사용자 추가 요구 “해당 클럽에 대한 대진표만”: 현재 클럽 경로로 목록을 요청하고 Repository에서 해당 `clubId` 및 미삭제 조건으로 조회함을 재확인했다. 참가자 조회도 원본 `clubId` 불일치 시 404로 차단한다. 화면 문구도 “이 클럽의 대진표”로 명시했다.
- 사용자 “최근 10개 + 더 보기 ㄱㄱ”에 따라 전용 후보 목록 API/페이지 DTO/Repository Slice와 FE 10개씩 추가를 구현했다. 목록 요청과 참가자 미리보기 요청의 버전을 분리해 더 보기가 선택 상태를 무효화하지 않는다. 기존 Plan 2 스테이징 내용은 이번 후속 변경으로 갱신하지 않았다.
- 실행한 백엔드 검증: `rtk .\gradlew.bat test --tests com.tennisfolio.Tennisfolio.club.service.ClubCompetitionQueryServiceTest --tests com.tennisfolio.Tennisfolio.club.api.ClubCompetitionRoutesTest --tests com.tennisfolio.Tennisfolio.matching.repository.CompetitionReuseCandidatesRepositoryTest`. 생성일·ID 정렬, 클럽/삭제/모드 필터, 10/2 페이지, 빈 목록, 권한·음수 페이지 포함 29개 통과.

## Verification Log

| 범위 | 절차 | 결과 |
|---|---|---|
| 현재 구현·계약 | 생성 페이지/선택 UI·API·서비스·Entry/Repository 정적 확인 | PASS(정적 확인만) |
| Plan 1 JS/JSX 구문 | 설치된 Babel parser로 변경 파일 3개 파싱 | PASS; 최초 셸 따옴표 전달 오류 수정 후 재실행 |
| Plan 1 CSS 구문 | 설치된 PostCSS로 변경 CSS 파싱 | PASS |
| 후속 UI 포함 구문 | Babel parser로 JS/JSX 4개, PostCSS로 CSS 2개 재파싱 | PASS |
| Plan 1 변경/연결 | `rtk git diff --check`, 선택 컴포넌트 사용처·import·테마 변수 정적 확인 | PASS |
| 앱 동작·모바일/데스크톱 화면 | 브라우저 수동 확인 및 스크린샷 확인 미실행 | SKIPPED; 시각 검증 대기 |
| 프론트 테스트 | 명시적 실행 요청 없음. 테스트 코드 추가 없음 | SKIPPED |
| Plan 2 정적 검토 | 권한 선확인, 삭제/타 클럽/비고정 원본 차단, 일괄 활성 회원 조회, ID 순서·중복·제외 우선순위 및 생성자 호출부 확인 | PASS(정적 확인만) |
| Plan 2 서비스/MVC 테스트 | 위 Gradle 명령의 두 클래스, XML 결과 확인 | PASS; 서비스 13개·MVC 14개, 실패/오류/skip 0 |
| Plan 3 JS/JSX·CSS | Babel parser로 JS/JSX 5개, PostCSS로 CSS 1개 파싱 | PASS |
| Plan 3 정적 규칙 | 설치된 ESLint로 hook·패널·유틸·생성 페이지·clubApi 검사 | PASS |
| Plan 3 경쟁/보존 정적 검토 | 요청 버전으로 오래된 응답 무시, 클럽/계정 변경 시 폼 초기화, 최신 원본·회원 재조회 후 교체, 실패/취소 시 입력 보존 | PASS(실행 검증 아님) |
| 최근 10개 + 더 보기 | 변경 hook·패널·clubApi ESLint, diff 검사, 위 Gradle 명령의 Repository 테스트 | PASS; Repository 2개, 실패/오류/skip 0 |
| 최신 프론트 빌드 | `rtk npm run build` | PASS; 최초 sandbox 디렉터리 접근 오류 후 허용된 재실행 성공. 대형 chunk/lottie eval 경고 존재 |
| 최신 프론트 정적 검사 | 변경 hook·패널·선택 유틸·생성 페이지·clubApi ESLint | PASS |
