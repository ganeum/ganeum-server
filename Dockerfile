FROM eclipse-temurin:25-jre

RUN useradd --system --uid 10001 ganeum
WORKDIR /app
COPY build/app.jar app.jar
USER ganeum

ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
