# Production image of the backend. Build from the backend folder:  docker build -t msi-backend backend
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
RUN mvn -B -q -DskipTests package && cp target/msi-backend-*.jar /app.jar

FROM eclipse-temurin:25-jre
RUN useradd --system --create-home msi
WORKDIR /home/msi
COPY --from=build /app.jar app.jar
RUN mkdir -p /data/storage && chown -R msi /data
USER msi
# Inside a container the server must listen on all addresses; the proxy in front is the only way in.
ENV SERVER_ADDRESS=0.0.0.0 MSI_STORAGE_DIR=/data/storage COOKIE_SECURE=true MSI_FORWARD_HEADERS=native
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
