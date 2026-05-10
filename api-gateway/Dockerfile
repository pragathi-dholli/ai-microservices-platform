# ── Stage 1: Build ───────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

COPY pom.xml .
COPY api-gateway/pom.xml api-gateway/pom.xml

# Download dependencies first (cached layer)
RUN --mount=type=cache,target=/root/.m2 \
    mvn -f api-gateway/pom.xml dependency:go-offline -q || true

COPY api-gateway/src api-gateway/src

RUN --mount=type=cache,target=/root/.m2 \
    mvn -f api-gateway/pom.xml package -DskipTests -q

# Extract layered jar for optimal Docker caching
RUN java -Djarmode=layertools \
    -jar api-gateway/target/*.jar extract \
    --destination api-gateway/target/extracted

# ── Stage 2: Runtime ──────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Non-root user for security
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

COPY --from=build /workspace/api-gateway/target/extracted/dependencies/          ./
COPY --from=build /workspace/api-gateway/target/extracted/spring-boot-loader/    ./
COPY --from=build /workspace/api-gateway/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/api-gateway/target/extracted/application/           ./

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75 -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=10s --start-period=40s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-cp", "BOOT-INF/classes:BOOT-INF/lib/*", "org.springframework.boot.loader.launch.JarLauncher"]
