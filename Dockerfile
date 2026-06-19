# syntax=docker/dockerfile:1
# =============================================================================
#  Dockerfile multi-stage, parametrizado por MODULE
# =============================================================================
#  Um único Dockerfile constrói qualquer um dos serviços. O `docker-compose`
#  passa `--build-arg MODULE=<orders|order-saga|payments|inventory|shipping>`.
#
#  Por que multi-stage?
#    - Stage `build`: imagem Maven pesada (JDK + Maven) para COMPILAR.
#    - Stage `runtime`: imagem JRE enxuta, só com o .jar — menor superfície de
#      ataque e imagem final ~10x menor.
#
#  O stage `build` compila o REACTOR INTEIRO de uma vez. Como ele não depende do
#  ARG MODULE, o BuildKit reaproveita o cache desse stage entre os 5 serviços:
#  a compilação acontece uma vez só, mesmo gerando 5 imagens.
# =============================================================================

# ---------- Stage 1: build (compila todos os módulos) ------------------------
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /workspace

# Copiamos só os POMs primeiro: assim o download de dependências vira uma camada
# cacheável que só invalida quando um pom.xml muda (não a cada mudança de código).
COPY pom.xml .
COPY building-blocks/pom.xml building-blocks/
COPY contracts/pom.xml contracts/
COPY services/orders/pom.xml services/orders/
COPY services/order-saga/pom.xml services/order-saga/
COPY services/payments/pom.xml services/payments/
COPY services/inventory/pom.xml services/inventory/
COPY services/shipping/pom.xml services/shipping/
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -DskipTests dependency:go-offline || true

# Agora o código-fonte e a compilação de fato.
COPY building-blocks building-blocks
COPY contracts contracts
COPY services services
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -DskipTests package

# ---------- Stage 2: runtime (JRE + jar + agente OpenTelemetry) --------------
FROM eclipse-temurin:17-jre AS runtime
ARG MODULE=orders
WORKDIR /app

# Agente Java do OpenTelemetry: instrumentação AUTOMÁTICA (zero-code) de Spring
# MVC, JDBC, Kafka client e Redis. Ele propaga o trace context pelos headers do
# Kafka, permitindo seguir um trace de ponta a ponta Orders → Saga → Inventory.
ADD https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/latest/download/opentelemetry-javaagent.jar /app/otel-agent.jar

COPY --from=build /workspace/services/${MODULE}/target/app.jar /app/app.jar

# JAVA_TOOL_OPTIONS é lido automaticamente pela JVM no startup.
ENV JAVA_TOOL_OPTIONS="-javaagent:/app/otel-agent.jar"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
