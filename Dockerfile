FROM node:24-alpine AS web
WORKDIR /web
COPY web/package*.json ./
RUN npm ci
COPY web/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-17 AS api
WORKDIR /api
COPY api/pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY api/src ./src
COPY --from=web /web/dist/approval-desk-web/browser ./src/main/resources/static
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:17-jre
RUN useradd --system app
USER app
COPY --from=api /api/target/approval-desk-api-*.jar /app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
