# Build
FROM eclipse-temurin:24-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -q -B dependency:go-offline
COPY src src
# Tests laufen in CI, nicht im Image-Build
RUN ./mvnw -q -B -DskipTests package && cp target/fuersorgebuch-backend-*.jar /app.jar

# Laufzeit
FROM eclipse-temurin:24-jre
RUN useradd --system --uid 10001 fsb
USER fsb
COPY --from=build /app.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
