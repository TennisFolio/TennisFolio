# Feature: 테니스 대진표 홈페이지 검색 노출 개선

## 1. Goal

`테니스 복식 대진표`로는 노출되지만 `테니스 대진표`로 찾기 어려운 홈페이지의 검색 관련성과 콘텐츠 접근성을 개선한다.
색인은 정상이라는 사용자 확인을 근거로, 색인 등록보다 실제 기능을 설명하는 콘텐츠에 집중한다. 검색 순위 상승 자체를 완료 조건으로 보장하지 않는다.

## 2. User Flow

검색 또는 직접 방문 → 테니스 복식 대진표 기능 확인 → 기존 폼으로 생성 → 사용법·예시·FAQ 확인 → 경기 운영 및 링크 공유

## 3. Spec

- 제목: `테니스 대진표 만들기 | 복식 자동 편성·경기 운영 - TennisFolio`.
- H1: `테니스 대진표 만들기`. 바로 아래에서 복식 전용임을 설명한다.
- 생성 폼의 위치와 기존 API·입력·생성·이동 동작을 유지한다.
- 폼 아래에 3단계 사용법, 8명·2코트의 설명용 예시, 진행형/전체 대진의 차이, 복식·인원·공유 관련 FAQ를 제공한다.
- 안내 내용은 현재 코드가 지원하는 기능으로 한정한다. 단식·토너먼트 지원이나 완전한 공정성을 주장하지 않는다.
- Vite HTML 변환에서 순수 React 안내 컴포넌트를 정적 렌더링하여 초기 HTML에도 같은 내용을 제공한다. 새 의존성·백엔드·실시간 SSR 서버는 추가하지 않는다.
- 초기 HTML의 대체 안내는 React 실행 시 교체된다. 실패하거나 JavaScript가 꺼지면 사용 안내와 실행 필요 메시지를 유지한다.
- SPA의 공용 index.html을 사용하므로 비홈 경로는 개발 서버에서 대체 안내를 넣지 않는다. 운영 SPA fallback의 초기 안내는 공용이지만 React 실행 후 각 경로 화면으로 교체된다.
- canonical은 홈페이지 컴포넌트에서 `/`에만 설정한다. 공용 HTML에 홈페이지 canonical을 넣어 다른 경로를 홈페이지로 지정하지 않는다.
- robots.txt에 사이트맵 주소를 추가하고 사이트맵의 실제와 맞지 않는 오래된 lastmod는 제거한다. 비공개 클럽/개인 대회 URL은 추가하지 않는다.

## 4. Design Review

- 메타태그만 변경: 작지만 실제 사용법·초기 본문 부재를 해결하지 못한다.
- **안내 보강 + 안내 부분 정적 렌더링(선택)**: 기존 폼을 유지하면서 사용자와 크롤러 모두 같은 안내를 읽는다.
- 전체 SSR 전환: 라우팅·브라우저 전역·인증 처리 변경이 커서 이번 범위에서 제외한다.
- Frontend: `home/CompetitionIntro.jsx`, `home/CompetitionGuide.jsx`에 정적 안내를 분리한다. 브라우저 상태·router 의존성을 넣지 않는다.
- Vite: `plugins/homepageHtml.js`가 초기 본문과 메타 제목·설명을 삽입한다. SEO 문자열은 공통 모듈로 공유한다.
- 스타일: 기존 Competition 디자인 시스템과 theme 변수를 사용한다. 새 색상은 추가하지 않는다.
- Controller/Service/Domain/DB/권한: 변경하지 않는다.
- 외부 후속 작업: 배포 후 Search Console URL 검사·재크롤링 요청, 검색어별 노출수·평균 순위 추적.

## 5. Plan / Commit Units

- [x] `feat(seo): add useful homepage content and static HTML`
  - 구현: 소개/사용법/예시/FAQ, 초기 HTML 변환, 공유 메타 데이터, 홈페이지 canonical.
  - 검증 의도: 초기 HTML에 H1·안내가 존재하고 React 화면에 중복되지 않으며 폼이 유지되는지 확인.
  - 검증: 변경 파일 ESLint, 개발 서버 HTML 응답 확인, 모바일/데스크톱 수동 화면 확인. 테스트 코드는 작성하지 않는다.
- [x] `fix(seo): align crawler discovery and document rollout`
  - 구현: robots 사이트맵 참조, sitemap lastmod 정리, 검증 및 Search Console 추적 절차 기록.
  - 검증 의도: XML·robots의 도메인과 홈페이지 URL 일치.
  - 검증: `rtk git diff --check`, 개발 서버 robots.txt·sitemap.xml 읽기.

## 6. Development Validation

- Java/Gradle/npm 빌드와 프론트 테스트는 별도 실행 요청이 없어 생략한다.
- `rtk proxy node node_modules/eslint/bin/eslint.js <변경 JS/JSX 파일>`로 정적 검사한다.
- 개발 서버를 사용해 HTML 변환과 화면을 수동 점검한다. npm build 성공이나 운영 반영 완료로 해석하지 않는다.
- 배포 후 URL 검사의 렌더링 HTML과 Google이 선택한 canonical을 확인한다.
- Search Console 실적에서 `테니스 대진표`, `테니스 복식 대진표`, `테니스 대진표 만들기`의 페이지별 노출수·클릭수·평균 순위를 이전 28일과 비교한다.

## 7. Session Handoff

- 상태: VERIFY (구현·정적 검사·수동 화면 확인 완료, 빌드와 배포 후 검색 검증 대기)
- 승인 근거: 홈페이지 개선 제안 후 사용자가 main 최신화·새 브랜치에서 작업 시작을 요청했다.
- 브랜치: `feat/homepage-seo`, 기준 main: `455ab52`.
- 기존 `.gitignore` 변경과 미추적 로컬 파일은 작업 범위에서 제외하고 보존한다.
- 커밋·푸시·배포는 이번 요청에 포함되지 않는다.
- 개발 서버: `http://127.0.0.1:5186/`. 실제 생성 API 연동은 백엔드가 실행되지 않아 미검증이다.

## 8. Verification Log

- 2026-12-15: 운영 `/`, `/robots.txt`, `/sitemap.xml` 모두 HTTP 200. 크롤링 차단 없음. 초기 root는 비어 있었고 제목은 복식 대진표 중심이었다.
- 2026-12-15: 사용자가 Search Console 색인 등록 및 복식 검색어의 1페이지 노출을 확인했다.
- 2026-12-15: 변경한 Vite 설정·플러그인·JS/JSX 파일 ESLint 통과, `git diff --check` 통과.
- 2026-12-15: Vite 개발 서버 홈페이지 응답에서 H1·사용법·예시·FAQ와 실제 메타 문자열을 확인했다. `/clubs` 응답에는 홈페이지 대체 본문을 삽입하지 않았다.
- 2026-12-15: React 렌더링 후 홈페이지의 H1·폼·안내·description·og:image는 각각 1개이며 canonical은 `https://tennisfolio.net/`이다. 가로 넘침 없음.
- 2026-12-15: `/clubs` 직접 진입 후 홈페이지 안내·폼·canonical이 남지 않는 것을 확인했다.
- 2026-12-15: 모바일 375×812와 데스크톱 1440×1000 전체 화면 스크린샷을 각각 `qa-artifacts/homepage-seo-mobile.png`, `qa-artifacts/homepage-seo-desktop.png`에 저장하고 직접 열었다. 제목·본문·표·FAQ의 여백과 가독성, 폼 위치 및 잘림 없음을 확인했다.
- 2026-12-15: 브라우저에는 미실행 백엔드 `localhost:8080/api/auth/me` 요청 실패와 기존 MSW 미처리 경고가 있다. 생성·인증·저장 성공 여부는 판정하지 않았다.
- 2026-12-15: robots와 sitemap 개발 서버 응답 확인. 빌드·프론트 테스트는 사용자 실행 요청이 없어 생략했다. 운영 배포와 Search Console 재크롤링은 미실행이다.
