FROM node:24-alpine AS frontend
WORKDIR /web
COPY frontend/package*.json frontend/.npmrc ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /build
COPY backend/pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY backend/src ./src
COPY --from=frontend /web/dist ./src/main/resources/static
RUN mvn -B -q verify

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd -g 10001 lab && useradd -u 10001 -g lab -M lab
COPY --from=backend --chown=10001:10001 /build/target/lab-reserve-1.0.0.jar app.jar
COPY --from=backend --chown=10001:10001 /build/target/classes/edu/ustb/lab/Healthcheck.class /app/health/edu/ustb/lab/Healthcheck.class
USER 10001:10001
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai"
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 CMD ["java","-cp","/app/health","edu.ustb.lab.Healthcheck"]
ENTRYPOINT ["java","-jar","/app/app.jar"]
