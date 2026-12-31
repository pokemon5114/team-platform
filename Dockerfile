# ---------- 阶段一:构建前端 ----------
FROM node:20-alpine AS frontend
WORKDIR /build/frontend
COPY frontend/package.json ./
RUN npm install
COPY frontend/ ./
RUN npm run build

# ---------- 阶段二:构建后端(内置前端静态资源) ----------
FROM maven:3.9-eclipse-temurin-17 AS backend
WORKDIR /build/backend
COPY backend/pom.xml ./
RUN mvn -B dependency:go-offline
COPY backend/src ./src
# 前端产物写入后端静态资源目录,由 Spring Boot 一并托管
RUN rm -rf src/main/resources/static && mkdir -p src/main/resources/static
COPY --from=frontend /build/frontend/dist/ ./src/main/resources/static/
RUN mvn -B clean package -DskipTests

# ---------- 阶段三:运行 ----------
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
# 容器内无 MySQL,默认使用 H2;接入外部 MySQL 时把 SPRING_PROFILES_ACTIVE 覆盖为 mysql
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms256m -Xmx512m" \
    APP_UPLOAD_DIR=/app/uploads \
    SPRING_PROFILES_ACTIVE=h2
RUN mkdir -p /app/uploads
COPY --from=backend /build/backend/target/team-platform-0.1.0.jar app.jar
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s \
    CMD wget -qO- http://127.0.0.1:8080/api/v1/health || exit 1
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
