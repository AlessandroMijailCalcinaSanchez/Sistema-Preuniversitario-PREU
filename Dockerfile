FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -B verify
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/sige-preu-java-1.0.0-RC4.jar /app/sige.jar
ENV PREU_BIND_ADDRESS=0.0.0.0 PREU_JAVA_PORT=8081 PREU_HTTPS=1
EXPOSE 8081
ENTRYPOINT ["java","-jar","/app/sige.jar"]
