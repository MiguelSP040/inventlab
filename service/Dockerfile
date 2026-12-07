FROM maven:3.9.12-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S inventlab && adduser -S -G inventlab inventlab
COPY --from=build /app/target/inventlab-0.1.0-SNAPSHOT.jar app.jar
USER inventlab
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
