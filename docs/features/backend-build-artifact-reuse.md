# 백엔드 배포 빌드 결과물 재사용

## 목표 / 원인

Docker builder에서 Gradle 플러그인 의존성을 다운로드하던 중 Maven Central이 HTTP 429를 반환했다.
테스트 job과 Docker builder가 별도 환경에서 같은 의존성을 내려받는 구조를 개선한다.
기존 tzdata 설치 실패와 별개의 오류이며, ARM64 런타임 이미지 다운로드 실패가 아니다.

## 설계 / Plan

- CI 테스트 job: Gradle wrapper로 `clean test bootJar`를 실행하고 Gradle 캐시를 사용한다.
- 테스트 성공 시에만 실행 JAR을 동일 workflow 실행의 `backend-jar` artifact로 전달한다.
- 배포 job: artifact를 `build/libs`로 내려받고 Docker `ci-runtime` target을 빌드한다.
- Docker `ci-runtime`은 Gradle builder에 의존하지 않는다. ARM64 Java 이미지와 서울 시간대·기존 실행 인자를 유지한다.
- 기본 Docker 빌드는 마지막 `standalone` stage에서 기존 소스 빌드 경로를 사용한다.
- `clean test bootJar`는 plain JAR을 생성하는 `jar` task 대신 실행 JAR만 생성하므로 CI COPY 대상은 하나다.
- 커밋 단위: `fix: reuse tested backend jar for Docker deployment`.

## 한계 / 검증 기준

- 캐시가 없거나 CI 러너의 외부 IP가 제한되면 테스트 job에서도 HTTP 429가 발생할 수 있다. 제한 해제를 보장하는 수정은 아니다.
- 실제 CI에서 테스트 → artifact 업로드/다운로드 → ARM64 이미지 생성 성공을 확인해야 한다.
- 소스 빌드 경로의 전체 Docker 재현도 별도 확인한다.
- 근거: [GitHub artifact 공유](https://docs.github.com/en/actions/tutorials/store-and-share-data), [Maven Central 요청 제한과 캐시](https://central.sonatype.org/faq/429-no-repo-manager/).

## Session Handoff

- 상태: VERIFY / 로컬 정적 검사 통과. 실제 CI 성공 미확인.
- 범위: 사용자가 전달한 배포 오류의 수정. 커밋·push는 최종 확인 전 실행하지 않는다.
- 기존 무관한 미커밋 변경을 보존한다.
- 로컬 Java/Gradle/npm/Docker 빌드는 이번 오류 로그 전달을 새 빌드 실행 허가로 해석하지 않고 생략한다.

## Verification Log

| 검증 | 결과 |
|---|---|
| workflow와 Docker 경로·target 의존 관계 정적 검토 | PASS; 배포 job은 테스트 job 성공 이후 동일 실행의 artifact를 사용 |
| YAML 파싱·artifact 경로·CI target 분리 | PASS; 설치된 `js-yaml`과 Node assert로 확인. 최초 `yaml` 모듈 부재 후 기존 설치 모듈 사용 |
| 변경 공백 검사 | PASS; `rtk git diff --check` |
| 실제 GitHub Actions / ARM64 Docker 빌드 | SKIPPED; 수정 반영 후 확인 필요 |
