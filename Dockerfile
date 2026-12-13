
# ---------- Build stage ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
COPY vector-store.json .

RUN mvn clean package -DskipTests -B

# ---------- Run stage ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /app/target/constitution-chatbot-0.0.1-SNAPSHOT.jar app.jar
COPY --from=build /app/vector-store.json vector-store.json

ENV PORT=8080
EXPOSE 8080

# Use Shell form so the container can correctly expand the $PORT environment variable
ENTRYPOINT java -jar app.jar --server.port=$PORT