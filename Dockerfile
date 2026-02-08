# Build stage
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY . .
RUN ./mvnw -q -DskipTests package

# Runtime stage
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar

# Create log directory for structured file logging
RUN mkdir -p /var/log/legal-ai
ENV LOG_PATH=/var/log

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
