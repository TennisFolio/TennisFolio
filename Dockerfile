# ✅ 1단계: Gradle 빌드
# Gradle은 빌드 러너의 아키텍처에서 실행해 ARM64 에뮬레이션을 피한다.
FROM --platform=$BUILDPLATFORM gradle:8.5-jdk17 AS builder
WORKDIR /app
COPY . .
RUN gradle clean build -x test

# ✅ 2단계: 실제 실행
FROM eclipse-temurin:17-jdk-jammy AS runtime
# Temurin 이미지에 포함된 tzdata를 사용해 불필요한 패키지 설치를 피한다.
ENV TZ=Asia/Seoul
RUN ln -sf /usr/share/zoneinfo/Asia/Seoul /etc/localtime && \
    echo "Asia/Seoul" > /etc/timezone

ENTRYPOINT ["java", "-jar", "/app.jar", "--spring.config.location=file:/app/application.properties"]

# CI에서는 테스트 job에서 만든 실행 JAR을 사용해 Gradle을 다시 실행하지 않는다.
FROM runtime AS ci-runtime
COPY build/libs/*.jar /app.jar

# 기본 빌드는 기존처럼 소스에서 JAR을 생성한다.
FROM runtime AS standalone
ARG JAR_FILE=app/build/libs/*.jar
COPY --from=builder ${JAR_FILE} /app.jar
