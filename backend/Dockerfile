# ==========================================
# STAGE 1 - BUILD SPRING BOOT APPLICATION
# ==========================================

FROM eclipse-temurin:21-jdk AS builder

WORKDIR /app

COPY . .

RUN chmod +x gradlew

RUN ./gradlew --no-daemon bootJar

RUN mkdir -p /output && \
    cp build/libs/*-SNAPSHOT.jar /output/app.jar


# ==========================================
# STAGE 2 - RUN SPRING BOOT APPLICATION
# ==========================================

FROM eclipse-temurin:21-jre

WORKDIR /app

ENV TZ=Asia/Colombo

COPY --from=builder /output/app.jar app.jar

RUN groupadd --system cinema && \
    useradd --system --gid cinema cinema

USER cinema

EXPOSE 8082
EXPOSE 9090

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
