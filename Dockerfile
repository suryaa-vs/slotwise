
# Stage 1: Build application
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY .mvn .mvn
COPY mvnw pom.xml ./

RUN chmod +x mvnw

COPY src ./src

RUN ./mvnw -B clean package -DskipTests


# Stage 2: Run application
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

# Install curl for container health checks
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# Copy application JAR
COPY --from=builder --chown=10001:10001 /app/target/*.jar /app/app.jar

# Application port
EXPOSE 8080

# Run as non-root user
USER 10001:10001

# Docker container health check
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl --fail --silent http://127.0.0.1:8080/actuator/health || exit 1

# Start application
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
