# Build from the repository root:  docker build -f services/auth-service/Dockerfile .
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /src
COPY pom.xml .
COPY services services
RUN mvn -B -q -pl services/auth-service -am package -DskipTests

FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 app
WORKDIR /app
COPY --from=build /src/services/auth-service/target/*.jar app.jar
USER 10001
EXPOSE 8081 9081
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
