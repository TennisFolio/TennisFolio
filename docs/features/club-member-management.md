# Feature: 클럽 회원 관리

회원 상태와 가입 정보를 관리하는 대시보드 기능의 문서 인덱스다.

- [Spec](../superpowers/specs/2026-09-23-club-member-management-design.md): 목적, 사용자 흐름, 상태·API·오류 처리 규칙
- [Plan](../superpowers/plans/2026-09-23-club-member-management-implementation-plan.md): 파일별 구현 순서와 검증 계획
- [회원 관리 목업](club-member-management-mockup.html)
- [회원 상세 목업](club-member-detail-mockup.html)
- [엑셀 붙여넣기 등록 목업](club-member-bulk-paste-mockup.html)

## 모바일 목록 수정 (2026-12-29)

- 승인 범위: 사용자의 “회원관리에서 모바일 화면에서의 회원 목록이 엄청 이상해... 이거 수정해줘” 요청에 따른 목록 레이아웃 수정.
- 현황: 720px 이하에서 회원 정보가 라벨과 함께 다섯 줄로 펼쳐지고, 작업 라벨과 전체 너비 버튼이 한 줄의 공간을 나눠 사용한다.
- 현재 배치(2026-12-31 후속 승인 반영): 흰 배경과 행 구분선을 사용한다. 모바일은 왼쪽 이름 아래 성별·티어·상태를 묶고 오른쪽에는 `상세 ›`만 표시한다. `활동 중`·`휴면`·`탈퇴`는 정보로, 상세는 터치 높이 44px의 텍스트 액션으로 구분한다. PC는 상태 열을 유지하며 액션만 `상세 ›`로 통일한다. 기존 오른쪽 상태·수정/복구 배치는 이전 시안이다. 긴 이름·티어와 페이지 버튼은 줄바꿈한다.
- 디자인 근거: 사용자가 어제 클럽 대진표 생성에서 좋다고 한 방향을 요청했다. `competition-create-readiness.md`의 흰 배경 유지·핵심 정보 강조·중복 안내 간소화 승인 기록을 참고한다. 앞선 두 줄 카드안은 사용자 피드백으로 폐기했다.
- 범위: `MemberManagementList.jsx`, `Club.css`. 데스크톱 표와 기존 검색·상태 필터·페이지 이동·회원 상세 이동 계약을 유지한다.
- 계획: 셀별 클래스와 모바일 grid 배치 적용 → 빈 목록·로딩의 전체 열 표시 및 기존 이벤트 연결 정적 검토 → 모바일·데스크톱 시각 확인.

## Session Handoff

- 후속 승인(2026-12-31): 사용자의 “그래그거로해줘”에 따라 모바일 상태를 이름 아래 성별·티어와 묶고 오른쪽 액션을 모든 상태에서 `상세 ›`로 통일한다. PC 상태 열은 유지한다. `ACTIVE` 상태 표시는 `활동 중`으로 명확히 한다. 상태 변경·복구는 기존 상세 화면에서 수행한다.
- 후속 완료 / 상태: `VERIFY`. `MemberManagementList.jsx`, `MemberDetailForm.jsx`, `Club.css`의 표시·배치만 변경했다. 긴 이름·티어, 세 상태, 빈 목록·로딩의 정적 예시 화면과 JSX 린트·CSS 파싱·공백을 확인했다. 실제 로그인/API·상세 이동 이벤트는 미검증이다. 빌드·프론트 테스트 실행/코드 작성은 이번 요청에 포함되지 않는다. 아래 2026-12-29 인계는 이전 검증 이력이다.

- 상태 / 현재 phase: VERIFY / 모바일 회원 목록 수정 구현 및 예시 데이터 시각 확인 완료, 실제 로그인 화면 확인 대기.
- 승인 근거: 사용자 수정 요청 및 클럽 대진표 생성에서 마음에 들었던 방향을 참조하라는 후속 지시. 구체적인 두 줄 카드 디자인을 승인받았다는 앞선 기록은 정정한다. 제품 기능 및 API 변경 없음.
- 검증 권한: 빌드·프론트 테스트 실행과 테스트 코드 작성은 요청되지 않아 생략.
- 완료 / 남은 작업: 실제 목록 컴포넌트를 예시 데이터로 정적 렌더링한 HTML과 현재 CSS를 브라우저에서 캡처했다. 320/375/1280px 이미지를 직접 열어 확인했다. 실제 로그인 화면과 API·상호작용은 미확인.
- 다음 행동: 긴 이름·티어, 활동·휴면·탈퇴 상태, 빈 목록·로딩, 여러 페이지를 실제 화면에서 확인한다.

## Verification Log

| 범위 / 시나리오 | 명령 또는 수동 절차 | 결과 | 검증 대상과 이후 변경 |
|---|---|---|---|
| 2026-12-31 상태와 상세 액션 분리 | `rtk proxy node qa-artifacts/member-detail-action-preview.cjs`, 새 `tennisfolio-ui-qa/scripts/capture.cjs`로 정적 HTML 캡처 | PASS (예시 시각) | 320/375/720/721/1280px 가로 넘침 없음. 최종 320/375/1280px 및 빈 목록·로딩 375px 이미지를 직접 열어 이름·성별·티어·상태와 우측 `상세 ›` 분리를 확인. `qa-artifacts/member-detail-action-final/screen-*.png`, `member-detail-action-{empty,loading}-final/screen-375x900.png`. 실제 이벤트·API는 미검증 |
| 2026-12-31 표시 변경 정적 확인 | `src/tennisFolio`에서 `rtk proxy node node_modules/eslint/bin/eslint.js src/components/club/member-management/MemberManagementList.jsx src/components/club/member-management/MemberDetailForm.jsx`, PostCSS 파싱, `rtk git diff --check` | PASS (정적) | JSX 오류·경고 0. 상세 이동의 기존 `onOpenMember(member.id)` 유지. 상태 enum·API·저장 로직 변경 없음. 빌드·프론트 테스트는 SKIPPED |
| 모바일 셀 배치·긴 문자열·로딩·빈 목록 | CSS grid 영역, `minmax(0, 1fr)`, 줄바꿈 및 `colspan` 정적 검토 | PASS (정적 검토) | `MemberManagementList.jsx`, `Club.css` |
| 상태·검색·페이지·상세 이동 | 기존 props·이벤트 연결 및 변경 diff 정적 검토 | PASS (정적 검토) | 로직 변경 없음 |
| 커밋 준비 정적 검사 | 변경 JSX 3개 ESLint, `Club.css` PostCSS 파싱, `git diff --check` | PASS (정적 검사) | ESLint 오류 0, 기존 `ClubDashboardPage`의 `requestedMonth` hook 의존성 경고 1건. 수정 범위 밖 경고는 유지 |
| 예시 데이터 화면 시각 확인 | 실제 목록 컴포넌트 정적 렌더링 + 현재 CSS로 브라우저 캡처, 320/375/1280px 이미지 직접 열기 | PASS (예시 데이터 한정) | `qa-artifacts/member-management-flat-{320,375,720,1280}.png`. 모든 캡처 폭에서 문서 가로 넘침 없음. 긴 티어 줄바꿈, 세 상태, 작은 텍스트 액션 확인. 앱 전체 스타일·로그인 흐름·API는 미확인 |
| 빌드·프론트 테스트 | 미실행 | SKIPPED | 프로젝트 규칙에 따라 생략. 테스트 코드 추가·수정 없음 |
