# 클럽 모임 운영 흐름

## 목적

클럽 OWNER와 ADMIN이 로그인 권한으로 모임의 참석자와 대진표를 운영한다. 일반 무가입 대진표의 관리자 비밀번호·편집 토큰 흐름은 유지한다.

## 제공 흐름

- 클럽 모임에서 클럽원을 여러 명 선택해 한 번에 참가자로 추가한다.
- 선택한 클럽원은 `clubMemberId`를 가진 참석자로 저장한다. 게스트는 기존 단건 추가 흐름을 사용하며 자동 연결하지 않는다.
- 참석 응답 링크는 참석자에게, 대진표 결과 링크는 참가자와 관람자에게 보낸다.
- 클럽 모임 Competition은 OWNER/ADMIN이 추가 비밀번호 없이 관리한다.
- 대진표 삭제 시 경기·점수는 삭제되고 모임·참석자 명단은 유지된다. 모임 삭제 시 연관 데이터를 함께 삭제한다고 안내한다.
- 클럽 모임 생성은 코트 1개와 날짜 기반 제목을 기본으로 제시하며, 최근 모임의 운영 설정을 불러올 수 있다.

## API

`POST /api/clubs/{clubPublicId}/meetings/{meetingPublicId}/participants/bulk`

```json
{
  "clubMemberIds": [1, 2, 3],
  "attendanceStatus": "ATTENDING"
}
```

OWNER/ADMIN만 호출할 수 있다. 대상은 해당 클럽의 활성 클럽원이어야 하며, 요청에 중복·기존 참석자·정원 초과가 있으면 아무도 추가하지 않는다.

## 검증 로그

- `git diff --check` 통과
- 초기 작업에서는 Gradle 테스트와 프론트엔드 빌드를 실행하지 않았음. 리뷰 후 검증은 아래에 별도 기록.

## 리뷰 후 수정 계획

- 대진 모드는 `mode`, 클럽 운영 권한·공유 안내는 `clubMeeting`으로 분리한다.
- 게스트의 null `clubMemberId`를 일괄 추가 중복 검사에서 제외하고, 기존 클럽원 중복·정원 검증은 유지한다.
- 지난 설정은 목록의 첫 모임을 찾은 뒤 상세 API에서 정원까지 조회한다. 상세 조회 실패 시 불완전한 설정을 적용하지 않는다.
- 백엔드 회귀 테스트: 게스트 존재 시 일괄 추가 성공, 기존 클럽원 중복 거부, 정원 초과 시 저장하지 않음.
- 검증: 해당 서비스 테스트를 실패 재현 후 재실행하고 기존 클럽 API·서비스·대진표 권한·생성 테스트를 함께 확인한다.

## Session Handoff

- 상태: VERIFY / 리뷰 오류 3건 수정 완료, 백엔드 회귀 검증 통과. 브라우저 QA 미실행.
- 승인: 사용자의 “그래 그럼 수정해줘” — 앞서 보고한 오류 3건의 수정과 관련 회귀 검증.
- 프론트 테스트 코드·실행과 npm 빌드는 제외한다. 커밋·푸시는 요청하지 않음.
- 기존 미커밋 변경은 보존하고 위 수정 범위만 추가한다.

## Verification Log

- 수정 전 `MeetingAttendanceCommandServiceTest`: 3개 중 게스트 관련 2개 실패. null ID 조회 예외를 서비스 호출로 재현.
- 수정 후 아래 명령: 5개 클래스, 44개 테스트 통과. 게스트 등록 후 추가 성공·클럽원 중복 거부·정원 초과 시 미저장 확인.

```powershell
rtk .\gradlew.bat test --tests com.tennisfolio.Tennisfolio.meeting.service.MeetingAttendanceCommandServiceTest --tests com.tennisfolio.Tennisfolio.club.api.ClubMeetingControllerTest --tests com.tennisfolio.Tennisfolio.club.service.ClubMeetingCommandServiceTest --tests com.tennisfolio.Tennisfolio.matching.service.CompetitionAdminAuthorizationServiceTest --tests com.tennisfolio.Tennisfolio.meeting.service.MeetingCompetitionCreateServiceTest
```

- `CompetitionDetail.jsx`, `MeetingCreate.jsx`: 설치된 Babel parser로 JSX 구문 검사 통과. 브라우저 동작 검증과는 구분.
- 정적 검토: 고정형/진행형 UI는 `mode`, 비밀번호·공유 안내는 `clubMeeting`을 사용. 지난 정원은 기존 상세 API의 필드로 복원.
- `git diff --check` 통과. 프론트 테스트·별도 전체 빌드·npm 빌드·브라우저 QA는 실행하지 않음.
- 다음 작업: 고정형/진행형 화면 및 지난 설정의 전체·성별 정원 복원을 브라우저에서 확인. 커밋 시 로컬 설정·로그·브라우저 프로필은 제외.
