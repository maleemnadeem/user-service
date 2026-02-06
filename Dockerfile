# ---- Build stage ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Copy Maven wrapper and build files first for better cache
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN ./mvnw -q -DskipTests dependency:go-offline

# Copy source and build
COPY src src
RUN ./mvnw -q -DskipTests package

# ---- Runtime stage ----
FROM eclipse-temurin:21-jre
WORKDIR /app

# Copy built jar
COPY --from=build /app/target/*.jar app.jar

# Expose port (default Spring Boot)
EXPOSE 8080

# Config via env vars
ENV DB_URL=jdbc:postgresql://localhost:5432/db \
    DB_USER=postgres \
    DB_PASSWORD=admin \
    JWT_SECRET=dev-secret-key-identity-service-2026-very-secure-32chars \
    JWT_EXPIRATION=3600000 \
    OTP_RESEND_MAX=3

# Run app
ENTRYPOINT ["java","-jar","/app/app.jar"]