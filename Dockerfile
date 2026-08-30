# syntax=docker/dockerfile:1

# --- Build stage: compile and package the application ---
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Cache dependency resolution separately from source changes.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src src
RUN mvn -B -q clean package -DskipTests

# --- Runtime stage: minimal JRE image, configuration via environment only ---
FROM eclipse-temurin:21-jre-jammy AS runtime
WORKDIR /app

RUN useradd --system --create-home --shell /usr/sbin/nologin mcp
COPY --from=build /build/target/*.jar app.jar
RUN chown mcp:mcp app.jar
USER mcp

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
