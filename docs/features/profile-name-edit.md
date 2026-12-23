# Feature: 로그인 후 닉네임 변경

## 1. Goal

로그인한 사용자가 처음 설정한 닉네임을 프로필 메뉴에서 변경한다.
화면 용어는 기존 프로필 설정과 같은 `닉네임`, 저장 필드는 `User.nickName`을 사용한다.

## 2. User Flow

```text
로그인 → 상단 프로필 → 닉네임 변경 → 현재 닉네임 수정 → 저장 → 변경된 프로필 표시
```

## 3. Spec

- 프로필 메뉴에 `닉네임 변경` 진입 버튼을 추가한다.
- 수정 화면은 현재 닉네임을 미리 채우고 저장·취소 기능을 제공한다.
- 앞뒤 공백을 제거한 1~10자를 허용한다. 빈 값과 변경 없는 값은 저장할 수 없다.
- 저장 중 중복 제출과 입력을 막는다. 실패하면 입력을 유지하고 재시도 안내를 표시한다.
- 취소는 서버에 저장하지 않으며 다음 진입 시 현재 저장된 값으로 시작한다.
- 기존 `PATCH /api/auth/profile`에 `{ nickName, gender }`를 전송하며 현재 성별을 유지한다.
- 클럽 수정 화면의 조회는 `currentUser.userId`와 클럽 `publicId`에 의존한다. 같은 사용자의 닉네임 변경으로 미저장 클럽명·설명·등급을 재초기화하지 않는다.
- 응답의 `data.data`를 App의 `currentUser`에 반영하고 수정 화면을 닫는다.
- 최초 프로필 설정은 기존의 필수 닉네임·성별 입력 흐름을 유지한다.
- 별도의 실명 필드, 성별 수정, 닉네임 중복 검사, DB 변경은 범위에 포함하지 않는다.
- 클럽 대시보드는 공통 헤더를 숨기므로 홈으로 이동한 뒤 프로필 메뉴에서 수정한다.
- 이미 조회한 클럽 계정 목록의 즉시 갱신은 범위 밖이며 재조회 시 현재 사용자 닉네임을 사용한다.

## 4. Design Review

- API / Service / Domain / Persistence: 기존 AuthController, AuthProfileService, User 및 저장 로직을 재사용한다.
- Security: 인증된 사용자 자신의 프로필을 수정하는 기존 인증 계약을 유지한다.
- Frontend: `App.jsx`가 저장과 사용자 상태 갱신을 맡고 `Layout.jsx`가 프로필 메뉴 진입을 맡는다.
- UI: `components/auth/ProfileNameEditForm.jsx`에 입력·검증·저장·오류 표시를 모으고 기존 프로필 스타일을 활용한다.
- 대안: 별도 설정 페이지는 여러 계정 설정을 추가할 때 유리하지만 이번 범위에는 메뉴 내 수정이 단순하다.
- 최초 설정 화면에 수정 모드를 추가하는 대안은 성별 필수 입력과 닉네임 단독 수정의 책임을 섞으므로 별도 폼을 사용한다.
- 기존 API가 닉네임 재수정을 지원하므로 백엔드와 DB를 변경할 필요가 없다.

## 5. Plan / Commit Units

- [x] `feat: allow signed-in users to edit their nickname` — 구현·정적 검사 완료, 실행 QA 대기.
  - 구현: `src/tennisFolio/src/App.jsx`, `Layout.jsx`, `Layout.css`, `components/auth/ProfileNameEditForm.jsx`에서 메뉴 진입·현재 값·저장·취소·상태 갱신을 연결한다. 필요 스타일은 auth 폴더에 둔다.
  - 검증 시나리오: 정상 저장, 앞뒤 공백, 빈 값, 10자 경계, 변경 없는 값, 취소 후 재진입, 저장 실패 후 재시도, 중복 제출 방지, 새로고침 후 유지, 최초 프로필 설정 유지.
  - 검증 기준: API 경로·요청·응답을 정적으로 대조하고 승인된 실행 환경에서 모바일·데스크톱 수동 확인. 프론트 테스트 코드 작성·실행 및 빌드는 별도 허가 없이는 하지 않는다.

## 6. Development Validation

- [ ] 프로필 메뉴에서 닉네임 변경을 완료한다.
- [ ] 실패·취소·중복 제출 흐름이 의도와 일치한다.
- [ ] 기존 성별과 최초 설정 흐름을 유지한다.
- [ ] 저장 응답과 로그인 사용자 상태를 일치시킨다.

## 7. Final QA Checklist

- [ ] 모바일·데스크톱 화면과 키보드 조작을 확인한다.
- [ ] 새로고침·재로그인 이후 변경한 닉네임을 확인한다.
- QA 기준: [qa-checklist.md](../workflows/qa-checklist.md).
- Definition of Done: [development-workflow.md](../workflows/development-workflow.md).

## 8. Change Log

| Date | Change | Reason |
|---|---|---|
| 2026-12-22 | 설계·구현 계획 초안 작성 | 로그인 후 이름 변경 요청 |
| 2026-12-22 | 프로필 메뉴와 닉네임 수정 폼 구현 | 사용자 설계 승인 |

## Session Handoff

- 상태 / 현재 phase: VERIFY / 승인 범위 구현·정적 검토 완료, 브라우저 실행 QA 대기.
- 설계 승인: 사용자가 “ㅇㅇ 구현하자!”로 본 문서의 설계·구현 계획을 승인했다.
- 검증 권한: 빌드·테스트 실행의 별도 요청 없음. 해당 명령은 실행하지 않았으며 테스트 코드를 작성하지 않았다. 정적 ESLint 및 diff 검사는 수행했다.
- 작업 기준: `feat/shared-ui-design-system`에서 `feat/profile-name-edit` 브랜치를 생성했다. 기존 untracked 파일은 보존했다.
- 완료 / 남은 작업: App의 기존 저장 콜백 연결, Layout의 수정 진입·저장·닫기 제어, 별도 ProfileNameEditForm과 CSS 구현 완료. 브라우저 동작·시각 QA 및 실제 저장 유지 확인은 미실행.
- 미해결 판단 / 차단 사유 / 재개 조건: 별도 제품 판단 없음. 실행 검증 시 프로젝트 명령 권한과 환경 확인 필요.
- 다음 행동: 검증 요청 시 모바일·데스크톱에서 위 시나리오와 실제 API 저장·새로고침 결과를 확인한다. 아직 전체 검증 완료 상태가 아니다.

## Verification Log

| 범위 / 시나리오 | 명령 또는 수동 절차 | 결과 | 검증 대상과 이후 변경 |
|---|---|---|---|
| 기존 계약 조사 | App, Layout, AuthProfileService, AuthMeResponse, authApi 소스 확인 | PASS (정적 조사) | 닉네임·성별 저장 API 존재, 수정 진입 UI 없음 |
| 변경 파일 정적 검사 | `rtk node node_modules/eslint/bin/eslint.js src/App.jsx src/Layout.jsx src/components/auth/ProfileNameEditForm.jsx` (프론트 디렉터리) | PASS | 수정한 JSX의 ESLint 오류·경고 없음 |
| 변경 공백 검사 | `rtk git diff --check` | PASS | App, Layout, Layout.css 변경 |
| FE / BE 계약 | 소스 대조: PATCH `/api/auth/profile`, 현재 gender 유지, 응답 `data.data` 반영 | PASS (정적 검토) | 서버 변경 없음, 최초 설정 유지 |
| 빌드·프론트 테스트 | 실행하지 않음 | SKIPPED | 프로젝트 규칙에 따라 별도 실행 요청 없음 |
| 2026-12-23 PR 리뷰 수정 | `ClubEditPage` 조회 effect의 사용자 의존성을 `userId`로 제한 | 정적 검토 완료 | 동일 사용자 닉네임 변경 시 재조회 방지. 사용자 ID·클럽 publicId 변경 시 재조회 유지. 브라우저 재현 검증은 미실행 |
| 브라우저 동작·시각 QA, 실제 저장 유지 | 실행하지 않음 | SKIPPED | 모바일·데스크톱 화면 및 API 연동은 실행 확인 대기 |
