# Multi-stage build for AlgoVerse (pure Java 17+, zero external dependencies)
# Works on Render Free Docker Web Service and Hugging Face Spaces (Docker Space)

FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app

COPY src/main/java ./src/main/java
COPY src/main/resources/web ./src/main/resources/web

RUN mkdir -p out \
    && find src/main/java -name "*.java" > sources.txt \
    && javac -encoding UTF-8 --release 17 -d out @sources.txt \
    && rm sources.txt \
    && cp -r src/main/resources/web out/web

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

COPY --from=build /app/out ./out
COPY --from=build /app/src/main/resources/web ./src/main/resources/web

RUN mkdir -p /app/data && chmod 777 /app/data

ENV PORT=8080
ENV DATA_DIR=/app/data

EXPOSE 8080 7860 10000

CMD ["sh", "-c", "exec java -Xmx384m -cp out com.algoverse.Main ${PORT:-8080}"]
