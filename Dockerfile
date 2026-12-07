# ==========================================
# Stage 1: Build the Spring Boot application
# ==========================================

FROM maven:3.9-eclipse-temurin-25 AS build

WORKDIR /app

# Copy Maven configuration first
COPY pom.xml .

# Download dependencies before copying source code
RUN mvn dependency:go-offline

# Copy application source code
COPY src ./src

# Build executable Spring Boot JAR
RUN mvn clean package -DskipTests


# ==========================================
# Stage 2: Run the application
# ==========================================

FROM eclipse-temurin:25-jre

WORKDIR /app

# Copy only the generated JAR from build stage
COPY --from=build /app/target/*.jar app.jar

# Application port
EXPOSE 8080

# Start Spring Boot application
ENTRYPOINT ["java", "-jar", "app.jar"]
