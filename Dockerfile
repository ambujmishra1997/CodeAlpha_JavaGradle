FROM eclipse-temurin:21-jdk AS builder
WORKDIR /app
COPY gradle/ gradle/
COPY gradlew settings.gradle build.gradle ./
COPY src/ src/
RUN sh gradlew --no-daemon clean test jar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=builder /app/build/libs/uptime-budget.jar app.jar
USER 10001:10001
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
