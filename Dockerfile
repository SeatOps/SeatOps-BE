# JAR는 GitHub Actions(또는 내 PC)의 Gradle이 만든다. 컨테이너에는 JRE만 둔다.
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# 앱은 root가 아닌 사용자로 돈다
RUN addgroup -S app && adduser -S app -G app

# build.gradle의 bootJar 이름과 같다
COPY build/libs/app.jar app.jar

# 2GB 서버 기준 기본값. 서버에서 바꾸려면 컨테이너 환경변수 JAVA_OPTS로 덮어쓴다
ENV JAVA_OPTS="-Xms384m -Xmx640m -XX:MaxMetaspaceSize=160m"

EXPOSE 8080
USER app

# exec로 java를 1번 프로세스로 띄워야 docker stop의 종료 신호를 받아 graceful 종료한다
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Duser.timezone=Asia/Seoul -jar app.jar"]
