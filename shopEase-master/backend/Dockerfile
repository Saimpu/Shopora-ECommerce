FROM eclipse-temurin:17-jre-jammy

WORKDIR /app

COPY target/shopease-0.0.1-SNAPSHOT.jar app.jar

RUN groupadd --system appgroup && \
    useradd --system --gid appgroup appuser

USER appuser

EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=65.0", "-jar", "app.jar"]