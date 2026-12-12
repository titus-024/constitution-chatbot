# ---------- Build stage ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Copy pom first to leverage Docker layer caching and avoid re-downloading dependencies every time
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy source code and vector store
COPY src ./src
COPY vector-store.json .

# Compile and package, skip tests
RUN mvn clean package -DskipTests -B

# ---------- Run stage ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Copy the jar from the build stage
COPY --from=build /app/target/*.jar app.jar
# Copy vector store, ensuring it can be found at startup
COPY --from=build /app/vector-store.json vector-store.json

# Render will inject PORT environment variable at runtime
ENV PORT=8080
EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java -jar app.jar --server.port=${PORT}"],,,,,where am going to create this?location?