# ---- Build stage ----
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build

# Keep the dependency manifest in its own layer so Docker can reuse it when sources change.
COPY pom.xml .

COPY src ./src
RUN mvn -q -B -DskipTests package

# ---- Runtime stage ----
FROM mcr.microsoft.com/openjdk/jdk:25-distroless
WORKDIR /app
COPY --from=build /build/target/waitingroom-backend.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
