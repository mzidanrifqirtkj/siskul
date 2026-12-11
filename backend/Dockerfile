### Build stage ###
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Layer dependency dulu agar rebuild cepat saat hanya kode yang berubah.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -q -B dependency:go-offline

COPY src/ src/
RUN ./mvnw -q -B -DskipTests package

### Runtime stage ###
FROM eclipse-temurin:21-jre
WORKDIR /app

# User non-root: container tidak berjalan sebagai root.
RUN useradd --system --uid 10001 --create-home app
COPY --from=build /app/target/*.jar /app/app.jar
USER app

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
