# ScoutLab : une seule image qui contient l'API Spring Boot ET le site React (servi par Spring).
# Construite par Render (ou tout hebergeur Docker) a partir du depot Git.

# 1. Site React -> fichiers statiques
FROM node:22-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2. API Spring Boot, avec le site dans /static
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY backend/pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY backend/src ./src
COPY --from=web /web/dist ./src/main/resources/static
RUN mvn -q -B -DskipTests package

# 3. Image finale, legere (JRE seul)
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /app/target/*.jar app.jar
USER app
# Offre gratuite = 512 Mo de RAM : on limite la memoire Java
ENV SPRING_PROFILES_ACTIVE=postgres,prod \
    JAVA_OPTS="-Xmx300m -Xss512k -XX:MaxMetaspaceSize=150m -XX:+UseSerialGC -XX:TieredStopAtLevel=1"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dserver.port=${PORT:-8080} -jar app.jar"]
