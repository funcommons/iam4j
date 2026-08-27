# ====================================================================
# iam4j-app 运行时镜像
#
# framework4j 是私有构件（不在公共 Maven 仓库），jar 在宿主机/CI 上先构建：
#   cd backend && mvn -pl iam4j-app -am package -DskipTests
#   docker build -t iam4j-app ./backend
# （等 framework4j 发布到私有仓库后可改回容器内多阶段构建）
# ====================================================================

FROM eclipse-temurin:17-jre

HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health | grep -q UP || exit 1

RUN groupadd -r iam4j && useradd -r -g iam4j iam4j
USER iam4j
WORKDIR /app

COPY --chown=iam4j:iam4j iam4j-app/target/*.jar app.jar

EXPOSE 8080
# JVM 容器感知内存；优雅停机依赖 spring server.shutdown=graceful（application-service.yml）
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
