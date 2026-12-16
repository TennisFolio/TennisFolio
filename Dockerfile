# ✅ 1단계: Gradle 빌드
# Gradle은 빌드 러너의 아키텍처에서 실행해 ARM64 에뮬레이션을 피한다.
FROM --platform=$BUILDPLATFORM gradle:8.5-jdk17 AS builder
WORKDIR /app
COPY . .
RUN gradle clean build -x test

# ✅ 2단계: 실제 실행
FROM eclipse-temurin:17-jdk-jammy
# Temurin 이미지에 포함된 tzdata를 사용해 불필요한 패키지 설치를 피한다.
ENV TZ=Asia/Seoul
RUN ln -sf /usr/share/zoneinfo/Asia/Seoul /etc/localtime && \
    echo "Asia/Seoul" > /etc/timezone

ARG JAR_FILE=app/build/libs/*.jar
COPY --from=builder ${JAR_FILE} app.jar
ENTRYPOINT ["java", "-jar", "/app.jar", "--spring.config.location=file:/app/application.properties"]
