# Build context is the repository root (see docker-compose.yml) so the dataset can be baked in.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app/backend
COPY backend/pom.xml .
RUN mvn -B -q dependency:go-offline
COPY backend/src ./src
# Tests run in CI / locally (`mvn test`); skipping them here keeps `docker compose up` fast.
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 skypath
COPY --from=build /app/backend/target/skypath-backend.jar app.jar
COPY flights.json /data/flights.json
ENV SKYPATH_DATA_FILE=/data/flights.json
USER skypath
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
