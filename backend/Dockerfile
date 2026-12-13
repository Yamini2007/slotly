# ---- Build stage (Java 21 JDK) ----
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

# Copy Maven wrapper, pom, and source, then build the executable JAR with Java 21
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/
RUN chmod +x mvnw && ./mvnw package -DskipTests -B

# ---- Runtime stage (Java 21 JRE) ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S slotly && adduser -S slotly -G slotly
USER slotly

COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
