FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY backend backend
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -q -pl backend/notification-service -am package -DskipTests

FROM tomcat:11.0-jre21-temurin
COPY --from=build --chown=10001:10001 /workspace/backend/notification-service/target/notification-service-1.0-SNAPSHOT.war /usr/local/tomcat/webapps/ROOT.war
RUN chown -R 10001:10001 /usr/local/tomcat
USER 10001:10001
EXPOSE 8080
CMD ["catalina.sh", "run"]
