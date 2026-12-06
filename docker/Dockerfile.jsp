FROM maven:3.9-eclipse-temurin-21 AS driver
WORKDIR /build
COPY backend/pom.xml ./
RUN mvn -B -q dependency:copy-dependencies -DincludeArtifactIds=opengauss-jdbc -DoutputDirectory=/driver
FROM tomcat:10.1-jdk21-temurin
COPY examples/jsp/ /usr/local/tomcat/webapps/ROOT/
COPY --from=driver /driver/ /usr/local/tomcat/webapps/ROOT/WEB-INF/lib/
COPY docker/jsp-entrypoint.sh /usr/local/bin/lab-jsp.sh
ENTRYPOINT ["bash","/usr/local/bin/lab-jsp.sh"]
