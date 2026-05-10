FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

COPY pom.xml .
COPY billing-service/pom.xml billing-service/pom.xml

RUN --mount=type=cache,target=/root/.m2 \
    mvn -f billing-service/pom.xml dependency:go-offline -q || true

COPY billing-service/src billing-service/src

RUN --mount=type=cache,target=/root/.m2 \
    mvn -f billing-service/pom.xml package -DskipTests -q

RUN java -Djarmode=layertools \
    -jar billing-service/target/*.jar extract \
    --destination billing-service/target/extracted

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

COPY --from=build /workspace/billing-service/target/extracted/dependencies/          ./
COPY --from=build /workspace/billing-service/target/extracted/spring-boot-loader/    ./
COPY --from=build /workspace/billing-service/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/billing-service/target/extracted/application/           ./

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75 -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8081

HEALTHCHECK --interval=30s --timeout=10s --start-period=40s --retries=3 \
    CMD wget -qO- http://localhost:8081/actuator/health || exit 1

ENTRYPOINT ["java", "-cp", "BOOT-INF/classes:BOOT-INF/lib/*", "org.springframework.boot.loader.launch.JarLauncher"]
