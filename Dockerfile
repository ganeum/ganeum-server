# jOOQ 코드 생성에 Docker가 필요해서 jar는 이미지 밖(배포 워크플로)에서 만들고 여기서는 복사만 한다.
FROM eclipse-temurin:25-jre

RUN useradd --system --uid 10001 ganeum
WORKDIR /app
COPY build/app.jar app.jar
USER ganeum

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
