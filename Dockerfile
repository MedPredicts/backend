    FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2/repository mvn --batch-mode --no-transfer-progress -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --no-create-home medpredict
COPY --from=build /workspace/target/backend-*.jar app.jar
USER medpredict
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
