FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
COPY packages/server packages/server
RUN --mount=type=cache,target=/root/.gradle,sharing=locked ./gradlew :packages:server:api-gateway:bootJar --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --create-home openbank
USER openbank
COPY --from=build /app/packages/server/api-gateway/build/libs/app.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
