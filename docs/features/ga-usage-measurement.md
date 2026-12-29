# Feature: GA 실제 사용 측정

## 1. Goal
방문, 생성, 경기 기록을 구분하고 일반·클럽 대진표를 같은 기준으로 분석한다.

## 2. User Flow
생성 화면 방문 → 생성 시도·성공/실패 → 상세 조회 → 점수 최초 기록/수정 → 재방문.

## 3. Spec
- 일반·클럽 생성 이벤트에 `competition_type`, `mode`, 참가자·코트·경기 수를 포함한다.
- 클럽 생성 시도·검증 실패·API 실패·성공 및 생성 화면 진입을 측정한다.
- 일반 점수 저장, 클럽 경기 완료, 클럽 완료 점수 수정은 API 성공 직후 공통 함수를 호출한다.
- `competition_score_saved`는 저장 성공마다, `competition_score_entry_completed`는 저장 전 서버 스냅샷에 유효 점수가 없던 Game의 첫 유효 기록에 보낸다.
- 유효 기록은 0보다 큰 점수가 하나 이상이거나 클럽 Game이 COMPLETED인 경우다. 일반 0:0 저장은 사용 시작으로 보지 않는다.
- 저장 이벤트에 `is_first_record`, `recorded_game_count`를 붙여 최초 기록과 수정, 활용 깊이를 구분한다. `mode`는 경기 방식, `view_mode`는 상세 화면 종류다.
- `competition_usage_started`는 저장 전 서버 스냅샷에 유효 기록이 없고 이번 저장으로 생길 때 전송한다. 브라우저 저장소로 같은 Competition의 반복 전송을 줄인다.
- `measurement_scope=browser_observed`를 명시한다. 동시 편집·저장소 삭제·다른 브라우저·점수 초기화로 인한 오차가 있어 전역 최초 이력이 아니다.
- 분석 코드와 저장소 실패는 생성·점수 저장의 성공 여부에 영향을 주지 않는다.
- 수동 전송 URL은 허용한 쿼리만 포함하고 초대 토큰 경로를 치환한다. 이름·닉네임·편집 토큰·초대 토큰을 이벤트 인자로 보내지 않는다.
- 서버 감사 이력, DB 변경, GA 관리자 설정 변경, 로그인 사용자 추적, 공유 추적, 자동 배포는 이번 범위에서 제외한다.

## 4. Design Review
- 기존 GA 유틸리티에 전송 방어를 두고 `competitionAnalytics.js`가 도메인 이벤트·중복 방지를 담당한다.
- 상세 페이지는 입력 중인 화면 상태 대신 마지막 서버 조회/저장 응답을 별도 ref에 보관한다.
- 편성 변경 성공 응답의 `game`과 `stat`도 모드 분기 전에 같은 ref에 반영한다. 점수가 초기화되면 이후 `recorded_game_count`에서 제외되고, 다시 유효 점수를 저장할 때 `is_first_record=true`로 판단한다. 기존 브라우저 최초 사용 이벤트 중복 방지 정책은 유지한다.
- 권한·API 계약·점수 저장 동작·화면 구성은 변경하지 않는다.
- GA만으로 시작하면 배포 범위가 작다. 서버 이력을 함께 추가하면 정확성이 높지만 저장 정책·백엔드 계약이 필요하므로 후속 phase로 분리한다.

## 5. Plan / Commit Units
- [x] `fix: isolate analytics failures and sanitize event URLs` — 구현, 정적 검토 완료.
  - 구현: `utils/analytics.js`의 전송·저장소 예외 방어와 URL 정규화.
  - 검증: diff와 구문 정적 검사. 저장소 접근 거부 시 업무 함수로 예외가 전파되지 않는지 검토.
- [x] `feat: measure competition creation and recorded usage` — 구현, 정적 검토 완료.
  - 구현: 생성 hook·클럽 생성 페이지·상세 페이지와 도메인 분석 유틸리티.
  - 검증: 최초 기록/반복 수정/실패/클럽 완료 경로의 호출 위치와 서버 상태 사용 여부 검토.
- [x] `docs: document GA reporting and verification handoff` — 운영 설정·미검증 범위 기록.
  - 구현: 이벤트 정의·집계 기준·GA 설정 및 미검증 항목 정리.
  - 검증: `rtk git diff --check`, `rtk npm run build` (src/tennisFolio).

## 6. Development Validation
- 초기 구현에서는 빌드·테스트를 생략했다. 후속 사용자의 “커밋하고 push하고 테스트해볼까?” 요청으로 관련 기존 프론트 테스트, 린트, npm 빌드를 실행했다.
- 새 프론트 테스트 코드는 작성·수정하지 않는다. 백엔드 변경이 없어 Java/Gradle 빌드는 생략한다.
- 구문 정적 검사와 diff 검토는 실행 테스트와 구분한다.

## 7. Final QA / GA 설정
- 배포 후 GA 실시간/DebugView에서 생성 성공·실패, 점수 최초 기록·수정, 클럽 완료를 확인한다.
- `competition_type`, `mode`, `score_action`, `measurement_scope`를 이벤트 범위 맞춤 측정기준으로 등록한다.
- `recorded_game_count`, `total_players`, `total_games`를 분석에 사용할 경우 맞춤 측정항목으로 등록한다. 단순 합계는 경기/참가자 고유 수가 아니다.
- `competition_create_success`, `competition_usage_started`를 핵심 이벤트로 지정한다.
- GA 향상된 측정의 브라우저 기록 기반 페이지 조회를 꺼 수동 page_view와 중복되지 않게 한다.
- 향상된 측정이 자동 전송하는 URL·폼 정보에도 토큰이 포함되지 않는지 별도로 확인한다.
- 사용 대진표 수는 `competition_usage_started` 단순 횟수 대신 public_id 고유 개수로 분석한다. 고유 ID는 일반 GA 맞춤 측정기준으로 등록하지 않고 필요하면 BigQuery로 집계한다.
- 7일 전환율·30일 반복 사용률·클럽별 정확한 사용량은 후속 서버 이력/집계에서 구현한다.
- `competition_score_entry_completed`는 과거의 매 저장 전송에서 최초 유효 기록 전송으로 의미가 바뀐다. 배포 전후 기간의 단순 비교는 피한다.

## 8. Change Log
| Date | Change | Reason |
|---|---|---|
| 2026-12-29 | GA 실제 사용 이벤트 보강 | 사용자의 브랜치 변경 및 GA 추가 요청 |
| 2026-12-29 | 편성 변경 응답을 분석용 서버 스냅샷에 반영 | P2 리뷰: 점수 초기화 이후 기록 경기 수·최초 기록 여부 오류 수정 |

## Session Handoff
- 상태 / 현재 phase: VERIFY / 빌드·기존 회귀 테스트 통과, 브라우저 및 GA 수신 확인 미완료.
- 승인: GA 구현 요청 및 사용자가 전달한 P2 리뷰에 따른 편성 변경 스냅샷 동기화 수정. 서버 저장 정책은 확대하지 않는다.
- 검증 권한: 사용자의 “커밋하고 push하고 테스트해볼까?” 요청으로 관련 테스트 실행·빌드·커밋 준비·브랜치 push 승인. AGENTS.md에 따른 staged 목록·검증 결과·메시지 제시 후 git commit 직전 확인은 별도 대기. 배포 요청은 없음.
- 작업 기준: feat/ga-usage-measurement, b40cd67은 원격 push 완료. P2 수정은 CompetitionDetail.jsx와 이 문서의 추가 변경이다. 기존 미추적 파일은 보존한다.
- 완료: 생성·점수 이벤트 보강, URL 정규화, 전송 실패 격리, JS/JSX 구문 정적 검사.
- 남은 작업: P2 수정의 별도 커밋/push는 미실행. gstack 실행 환경 복구 후 브라우저 검증, 배포 후 운영 GA 설정 및 수신 확인. 서버 이력은 후속 범위.

## Verification Log
| 범위 | 절차 | 결과 |
|---|---|---|
| 기존 상태 | 코드·배포 번들 읽기 | GA ID와 일반 생성/점수 이벤트 존재, 클럽 생성 이벤트 누락 확인 |
| JS/JSX 구문 | 설치된 @babel/parser로 변경 8개 파일 파싱 | PASS — 정적 구문 확인, 동작 테스트 아님 |
| diff 공백 검사 | `rtk git diff --check` | PASS |
| 이벤트 호출 흐름 | diff 정적 검토 | 생성/점수 API 성공 뒤 전송, 클럽 완료 후 조회 실패 전에도 저장 이벤트 전송 |
| 빌드·테스트·브라우저 QA | 사용자 명시 요청/실행 허가 없음 | SKIPPED |
| 기존 회귀 테스트 | src/tennisFolio에서 `rtk proxy node --test src/hooks/competitionCreateFormNames.test.mjs src/hooks/competitionCreateFormConfig.test.mjs src/utils/debouncedAction.test.mjs src/components/competition/detail/competitionDetailSummaryLabels.test.mjs src/components/competition/detail/competitionMatchTypeLabels.test.mjs src/page/competitionAccountClaim.test.mjs` | PASS — 6개 파일, 19개 테스트. GA 신규 이벤트 직접 검증은 아님 |
| 변경 파일 린트 | `rtk proxy node node_modules/eslint/bin/eslint.js`에 변경 JS/JSX 8개 파일 지정 | PASS — 오류·경고 없음 |
| 프로덕션 빌드 | `rtk npm run build` (src/tennisFolio) | PASS — 최초 샌드박스 경로 접근 오류 후 승인된 환경에서 성공. lottie-web eval·큰 번들 경고 있음 |
| 브라우저 QA | gstack browse.exe status, 서버 경로 지정 및 승인된 환경에서 재확인 | BLOCKED — 실행기가 server.ts를 찾지 못함. 앱 동작 실패로 판단하지 않음 |
| 실제 GA 수신 | 운영 GA 실시간/DebugView | SKIPPED — 미배포, 보고서 연결 없음 |
| P2 편성 변경 응답 | updateGameEntries의 점수 초기화 및 GameEntryUpdateResponse 계약과 FE 경로 정적 대조 | PASS — API 성공 후 모드 분기 전에 data.game/data.stat을 ref에 반영. 실패 경로에서는 갱신하지 않음. 브라우저 재현은 미실행 |
| P2 관련 회귀 테스트 | `rtk proxy node --test src/utils/debouncedAction.test.mjs src/page/competitionAccountClaim.test.mjs src/components/competition/detail/competitionDetailSummaryLabels.test.mjs src/components/competition/detail/competitionMatchTypeLabels.test.mjs` | PASS — 7개 테스트. 스냅샷 동기화의 직접 동작 테스트는 아님 |
| P2 린트 | `rtk proxy node node_modules/eslint/bin/eslint.js src/page/CompetitionDetail.jsx` | PASS |
| P2 빌드 | `rtk npm run build` (src/tennisFolio) | PASS — lottie-web eval·큰 번들 경고 유지 |
