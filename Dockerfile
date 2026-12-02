# Campus Library website in a container.
#   docker build -t campus-library .
#   docker run -p 7070:7070 -v library-data:/app/data campus-library

# 1) build: compile, run the tests and collect the runtime libraries
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
# the dependency plugin is named in full: looking it up by its short name needs extra metadata
# downloads from Maven Central, which made the build fail whenever that lookup timed out
ARG DEP=org.apache.maven.plugins:maven-dependency-plugin:3.8.1
RUN mvn -B -q -Dmaven.wagon.http.retryHandler.count=3 $DEP:go-offline
COPY src ./src
COPY database ./database
RUN mvn -B -q package -DskipTests \
 && mvn -B -q $DEP:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib

# 2) run: a small Java runtime image with only the jar and its libraries
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --home /app library && mkdir -p /app/data && chown library /app/data
COPY --from=build /src/target/campus-library.jar /app/campus-library.jar
COPY --from=build /src/target/lib /app/lib
USER library
# the SQLite database lives here; mount a volume to keep it between containers
VOLUME /app/data
EXPOSE 7070
ENV LIBRARY_PASSWORD=library123
ENTRYPOINT ["java", "-cp", "/app/campus-library.jar:/app/lib/*", "edu.campus.library.App", "--web"]
