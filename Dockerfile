# Start from the Quarkus image
FROM quay.io/quarkus/quarkus-micro-image:3.10.1

# Set the working directory
WORKDIR /work/

# Copy the built app (assumes you build with mvn package)
COPY target/quarkus-app/lib/ /work/lib/
COPY target/quarkus-app/*.jar /work/
COPY target/quarkus-app/app/ /work/app/
COPY target/quarkus-app/quarkus/ /work/quarkus/

# Default datasource env vars (can be overridden at runtime)
ENV QUARKUS_DATASOURCE_JDBC_URL=jdbc:postgresql://db:5432/test-weather \
    QUARKUS_DATASOURCE_USERNAME=weather \
    QUARKUS_DATASOURCE_PASSWORD=weather

EXPOSE 8080

CMD ["java", "-jar", "app.jar"]
