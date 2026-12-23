# Codex 작업 지침

이 저장소는 Spring Boot 백엔드와 React 프론트엔드로 구성된 TennisFolio 애플리케이션이다.

코드를 변경하기 전에 작업과 관련된 문서를 읽는다.

- 루트의 한국어 마크다운 문서: 제품·도메인 개요와 공통 용어. 현재 코드와 다를 수 있으므로 현황을 대조한다.
- `docs/features/<feature-name>.md`: 해당 기능의 요구사항, 승인 범위와 검증·인계 기록.
- matching 변경은 `src/main/java/com/tennisfolio/Tennisfolio/matching/ENTITY_DESIGN.md`가 있으면 읽는다. 현재 파일이 없으면 entity/service와 관련 기능 문서로 확인하고, 중요한 미확인 규칙은 질문한다.

인코딩 때문에 문서가 깨져 보이면 추측하지 않는다. 올바른 인코딩으로 다시 읽고, 해결되지 않으면 현재 코드와 사용자 확인을 근거로 삼는다.

## 응답 언어

- 사용자 설명, 작업 보고, PR 설명과 코드 리뷰는 기본적으로 한국어로 작성한다. 사용자가 다른 언어를 요청하면 그 요청을 따른다.
- 클래스·메서드·필드·API 경로·파일명은 원래 식별자를 유지한다.

## 도메인 용어 (Domain Language)

일반 대진표와 클럽 운영에서 다음 용어를 일관되게 사용한다.

| 용어 | 의미와 경계 |
|---|---|
| `User` | 로그인한 서비스 사용자. 표시 이름은 `User.nickName`이며 화면에서는 닉네임이라고 부른다. |
| `Club` | 클럽 회원, 운영 계정, 실력 등급과 클럽 대진표를 관리하는 단위. |
| `ClubAccount` | `User`와 클럽 운영 권한을 연결하는 계정. `accountId`로 사용자를 참조하고 역할은 `OWNER` 또는 `ADMIN`이다. 표시 이름은 현재 사용자 닉네임을 사용한다. |
| `ClubMember` | 클럽에서 관리하는 회원 명부의 사람. 로그인 사용자나 운영 계정과는 별개이며, 명부 등록만으로 운영 권한이 생기지 않는다. |
| `ClubSkillTier` | 클럽별 실력 등급. 다른 클럽의 등급을 혼용하지 않는다. |
| `Competition` | 사용자가 만드는 대진표·경기 운영 단위. 일반 대진표 또는 `clubId`로 연결한 클럽 대진표이며, 외부 API의 주 리소스이자 matching 모듈의 집합 루트다. 프로 대회 정보인 `Tournament`와 구분한다. |
| `CompetitionEntry` | 한 Competition에 등록된 참가자. 클럽 회원 또는 게스트이며, 클럽 회원 연결과 실력 등급 정보는 등록 시점의 스냅샷으로 보존한다. |
| `Game` | Competition 안에 생성·기록되는 개별 경기. Competition 전체를 Game이라고 부르지 않는다. |
| `GameEntry` | 개별 Game의 팀·선수 배정. CompetitionEntry 등록 자체와 구분한다. |
| `Schedule` | 생성된 경기 배치·대진 계획 또는 결과를 설명하는 용어. Competition 생성 리소스 이름으로 사용하지 않는다. |
| `Matching` | 공정한 경기 조합을 만드는 내부 알고리즘 관심사. 컨트롤러·애플리케이션 서비스·외부 API 리소스 이름으로 사용하지 않는다. |

- `Tournament`, `Season`, `Match`, `Player` 등 프로 테니스 정보의 기존 모듈·용어는 별도 도메인이다. matching 명명 규칙을 이유로 일괄 변경하지 않는다.
- `Meeting`과 참석·대기·불참 응답은 제거된 기능이다. 과거 문서나 종료 안내 경로가 남아 있어도 신규 운영 흐름의 전제로 삼지 않는다.
- 이름이나 닉네임이 같다는 이유로 User, ClubMember, CompetitionEntry를 연결하지 않는다. 각 도메인의 식별자를 사용한다.

## API 명명

- Competition 생성은 `POST /api/competitions`를 사용한다. `POST /api/matches`를 사용하지 않는다.
- `/matches`나 `/games` 형태의 리소스는 실제 경기 조회·관리에 사용한다.
- Competition 생성 응답은 클라이언트에 필요한 `publicId`, `editToken`만 반환한다.

## Java 명명

- 컨트롤러: `CompetitionController`
- 애플리케이션 명령 서비스: `CompetitionCommandService`
- 생성 요청 DTO: `CompetitionCreateRequest`
- 생성 응답 DTO: `CompetitionCreateResponse`
- 생성 메서드: `createCompetition`
- 대진 생성 메서드: `generateSchedule`

`MatchCandidate`, `MatchType`처럼 후보 생성·경기 유형을 설명하는 경우에만 내부 알고리즘에서 Matching 관련 명칭을 사용한다.

## 식별자와 권한

- `tb_competition.PUBLIC_ID`는 `Competition.publicId`에 매핑되는 URL용 공개 식별자다. 관리 권한의 증거로 사용하지 않는다.
- 생성 응답의 `editToken`은 클라이언트가 보관하는 편집 인증 토큰이다. 현재 `Competition` 엔티티의 필드나 `tb_competition.EDIT_TOKEN` 매핑으로 가정하지 않는다.
- 일반 대진표의 관리 권한과 클럽 대진표의 현재 운영 계정 권한을 구분한다. 클럽 대진표는 이전 생성자·일반 편집 토큰·관리 비밀번호로 운영 권한을 우회할 수 없다.
- 점수 저장은 관리 작업과 구분한다. 일반·클럽 대진표 모두 링크 방문자가 로그인·편집 토큰 없이 점수를 저장하는 현재 계약을 유지한다.

## 작업 규칙

- 기존 패키지 구조와 코딩 스타일을 따른다. 리팩터링은 요청된 도메인 경계로 제한한다.
- 작업에 필요하지 않은 생성 코드나 레거시 모듈의 이름을 변경하지 않는다.
- 사용자가 명시적으로 요청하지 않으면 git 커밋을 만들지 않는다.
- 커밋 요청이 있어도 staged 파일 목록, 테스트·검증 결과와 커밋 메시지를 먼저 보여주고 확인받은 뒤 `git commit`을 실행한다.
- 기능 개발 또는 phase 진행 요청을 받으면 구현 전에 `docs/workflows/development-workflow.md`를 읽고 따른다.
- `docs/superpowers/specs`, `docs/superpowers/plans`의 문서는 별도 언어 요청이 없으면 한국어로 작성한다. 기능 spec/plan 통합 위치는 개발 워크플로를 따른다.
- Competition UI는 `docs/competition-design-system.md`와 `src/tennisFolio/src/styles/competition-theme.css` 변수를 따른다. 새 하드코딩 색상이 필요하면 디자인 시스템 문서와 테마 변수를 같은 변경에서 갱신한다.
- 프론트엔드 테스트 코드는 사용자가 명시적으로 요청한 경우에만 작성·수정한다.
- 화면·프론트엔드 개발 후 테스트를 기본 실행하지 않는다. 명시적 테스트 요청 또는 해당 테스트 명령에 대한 허가가 있을 때만 실행한다.
- Java/Gradle 및 npm 빌드는 기본 실행하지 않는다. `.\gradlew.bat compileJava`, `.\gradlew.bat compileTestJava`, `.\gradlew.bat build`, `npm run build` 등 유사 명령을 포함한다.
- Java/Gradle 및 npm 빌드는 사용자가 검증·빌드·테스트를 명시적으로 요청했거나 해당 명령을 허용한 경우에만 실행한다.
- 이 규칙으로 빌드 검증을 생략하면 최종 응답에 생략 사실을 명시한다.

## 서비스 메서드 구성

애플리케이션 서비스의 공개 메서드는 업무 순서가 읽히도록 구성한다.

- 입력 정규화·검증 → 필요한 상태 조회 → 변경 적용 → 삭제·후속 처리의 흐름을 주로 조합한다.
- 복잡한 검증, 조회·매핑, 생성·수정, 삭제는 책임이 드러나는 private 메서드로 추출한다.
- `validateSkillTiers`, `findExistingById`, `saveOrUpdateSkillTiers`, `removeDeletedSkillTiers`처럼 도메인 행동으로 이름을 짓는다.
- 메서드 수를 늘리기 위해 단순한 한 줄 표현식을 분리하지 않는다. 별도 책임이나 의미 있는 업무 단계를 명확하게 할 때 추출한다.

## 프론트엔드 컴포넌트 분리

페이지가 커지면 책임별로 컴포넌트를 분리한다.

- 페이지는 데이터 로딩, 상태, 이벤트, 내비게이션과 상위 구성을 맡는다.
- 여러 페이지에서 공유하는 UI는 `components/<domain>/shared`에 둔다.
- 페이지별 UI는 `components/<domain>/<page-role>`에 둔다. 예: `components/club/dashboard`, `components/club/account-management`.
- 작은 입력·버튼부터 쪼개기보다 개요·명부·운영 패널처럼 구역 단위로 먼저 분리한다.
- 상태 선택 버튼, 참가자 필드, 명부 패널, 요약 칩, 확인 모달 등 반복 UI는 재사용되거나 의도를 명확히 할 때 추출한다.
- 순수 포맷팅·그룹화·집계·정규화 함수는 관련 유틸리티 모듈에 둔다. 예: `components/<domain>/shared/<domain>Utils.js`.
- localStorage 등 브라우저 저장소 처리는 해당 동작을 소유한 페이지 역할 폴더에 둔다.
- 공유 컴포넌트는 props로 페이지별 차이를 표현한다. 선택·제거 핸들러가 다른 명부 칩 등을 마크업 복제로 구현하지 않는다.
- 많은 props를 전달할 뿐인 일회성 래퍼로 단순 JSX를 숨기지 않는다.
- 파일 이동 후 import를 갱신하고 이전 경로의 import가 남지 않았는지 확인한다.

## Code Review Rules

- GitHub PR 리뷰의 제목·본문·요약·수정 제안은 한국어로 작성한다. 코드 식별자와 `P0`, `P1`, `P2` 등 심각도 표기는 유지한다.
- PR에서 도입하거나 악화시킨 구체적 문제를 지적한다. 발생 조건, 사용자·데이터 영향과 관련 파일·줄을 설명하며, 재현·검증하지 않은 내용을 확인한 사실처럼 쓰지 않는다. 단순 취향·포맷팅은 지적하지 않는다.

### 권한과 API 계약

- User 프로필, 클럽 명부·운영 계정, 대진표 관리 변경에서 본인 확인·클럽 소속·현재 역할 검증 누락과 FE/BE 경로·필드·응답 불일치를 확인한다. 타인의 데이터 변경이나 기존 사용자 흐름 단절로 이어질 수 있다.
- 공개 점수 저장에 로그인·관리 권한이 없다는 이유만으로 결함으로 판정하지 않는다. 대신 삭제된 Competition, 다른 Competition 소속 Game 수정, 허용 범위 밖 점수를 차단하는지 확인한다. 점수 외 관리 작업은 별도 권한을 유지해야 한다.

### 참가 기록과 데이터 보존

- 클럽 회원·등급 변경이 과거 Entry의 참가 스냅샷을 덮어쓰거나, 이름으로 회원을 연결하거나, Game 수만큼 참가를 중복 집계하는지 확인한다. 참가 집계에서는 삭제된 Competition과 미검증 과거 Entry를 제외해야 과거 기록·통계가 왜곡되지 않는다.
