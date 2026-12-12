# Stage 1: Build
FROM cgr.dev/chainguard/maven:latest AS build
WORKDIR /app

ENV MAVEN_OPTS="-Xmx512m -XX:+UseSerialGC"

COPY --chown=nonroot:nonroot pom.xml ./
RUN mvn dependency:go-offline -B

COPY --chown=nonroot:nonroot src ./src
RUN mvn package -DskipTests -B

# Stage 2: Runtime
FROM gcr.io/distroless/java21-debian12:nonroot
WORKDIR /app

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC"

COPY --from=build /app/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]