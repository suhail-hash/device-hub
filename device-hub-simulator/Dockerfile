# Stage 1: build the simulator and collect its libraries
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY . .
RUN mvn -B package dependency:copy-dependencies -DskipTests

# Stage 2: run it
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/target/device-hub-simulator-1.0.0-SNAPSHOT.jar app.jar
COPY --from=build /app/target/dependency/ lib/
CMD ["java", "-cp", "app.jar:lib/*", "de.suhail.simulator.SimulatedDevice"]