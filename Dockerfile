FROM maven:3.9.11-eclipse-temurin-17-alpine AS build
COPY . /build/
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests -f /build/pom.xml package

FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S gdd && adduser -S -G gdd gdd \
    && install -d -m 0755 /app \
    && install -d -m 0700 -o gdd -g gdd /var/lib/gdd
COPY --chmod=644 --from=build /build/target/gdd-*.jar /app/app.jar
COPY --chmod=755 docker/start-app.sh /app/start-app.sh
USER gdd
EXPOSE 8080
ENTRYPOINT ["/app/start-app.sh"]
