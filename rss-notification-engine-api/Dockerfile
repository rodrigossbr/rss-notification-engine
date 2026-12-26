# Estágio 1: Build (Compilação)
FROM eclipse-temurin:26-jdk-alpine AS build
WORKDIR /app

COPY .mvn/ .mvn
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw dependency:go-offline --no-transfer-progress

COPY config ./config
COPY src ./src
RUN ./mvnw clean package -DskipTests --no-transfer-progress

# Estágio 2: Runtime (Execução)
FROM eclipse-temurin:26-jre-alpine
WORKDIR /app

RUN addgroup -S rssgroup && adduser -S rssuser -G rssgroup
USER rssuser

COPY --from=build /app/target/*.jar app.jar

ENV SPRING_PROFILES_ACTIVE=prod

ENTRYPOINT ["java", \
            "-XX:+UseZGC", \
            "-XX:MaxRAMPercentage=75.0", \
            "-jar", "app.jar"]

EXPOSE 8080
