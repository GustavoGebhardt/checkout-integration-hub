FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY pom.xml .
COPY src ./src
RUN apt-get update && apt-get install -y --no-install-recommends maven && rm -rf /var/lib/apt/lists/* \
    && mvn -q -DskipTests package

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 hub
COPY --from=build /src/target/checkout-integration-hub-0.1.0.jar app.jar
USER hub
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
