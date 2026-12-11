FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
RUN sh ./gradlew --no-daemon bootJar -x test \
    && cp "$(find build/libs -name '*.jar' ! -name '*-plain.jar' | head -n 1)" app.jar

FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd -r zenith \
    && useradd -r -g zenith zenith
WORKDIR /app
COPY --from=build /app/app.jar app.jar
USER zenith
EXPOSE 8081
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD curl -f http://127.0.0.1:8081/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
