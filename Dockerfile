# Image du site en ligne (Render)
FROM eclipse-temurin:21-jdk
WORKDIR /app
# pilote PostgreSQL pour la base en ligne
ADD https://repo1.maven.org/maven2/org/postgresql/postgresql/42.7.4/postgresql-42.7.4.jar /app/lib/postgresql.jar
COPY src ./src
RUN mkdir out \
 && javac -encoding UTF-8 -d out $(find src -name "*.java") \
 && cp src/reservation/web/index.html src/reservation/web/emplois.json src/reservation/web/fsm.jpg out/reservation/web/ \
 && cp -r src/reservation/web/img out/reservation/web/
ENV DATA_DIR=/app/data
RUN mkdir -p /app/data
EXPOSE 8080
CMD ["java", "-Duser.timezone=Africa/Tunis", "-cp", "out:lib/postgresql.jar", "reservation.web.WebServer"]
