FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -B -ntp verify && cp target/sige-preu-java-*.jar /build/sige.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
# Las fuentes se usan al imprimir los carnés desde Java 2D.
RUN if ! command -v fc-match >/dev/null || ! fc-match sans | grep -q . ; then \
      apt-get update && apt-get install -y --no-install-recommends fontconfig fonts-dejavu-core && \
      rm -rf /var/lib/apt/lists/* ; fi
COPY --from=build /build/sige.jar /app/sige.jar
COPY railway-start.sh /app/railway-start.sh
ENV PREU_BIND_ADDRESS=0.0.0.0 PREU_HTTPS=1
EXPOSE 8081
ENTRYPOINT ["/bin/sh","/app/railway-start.sh"]
