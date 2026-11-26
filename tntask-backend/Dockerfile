# syntax=docker/dockerfile:1
# Stage build: đóng gói jar (bỏ qua test, test chạy ở CI/máy dev)
FROM maven:3-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests package \
    && cp target/*.jar app.jar

# Stage run: JRE nhẹ, chạy bằng user không root
FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system app && useradd --system --gid app --home /app app \
    && mkdir -p /app/uploads /app/data/meeting-audio && chown -R app:app /app
WORKDIR /app
COPY --from=build --chown=app:app /app/app.jar app.jar
USER app
ENV JAVA_OPTS=""
EXPOSE 8080
# Thư mục uploads/ (app.upload.dir) và data/meeting-audio/ (app.meeting-audio.dir) là volume ghi được bởi user app
# (tạo sẵn trong image để volume mới nhận quyền sở hữu của user app)
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
