# 1. 실행용 베이스 이미지 선택
# JAR 빌드는 호스트의 Gradle에서 수행하므로 컨테이너에는 JRE만 있으면 된다.
FROM eclipse-temurin:21-jre-alpine

# 2. 작업 디렉토리 설정
WORKDIR /app

# 3. JAR 파일 복사
COPY build/libs/*.jar app.jar

# 4. 컨테이너 시작 시 실행할 명령어
CMD ["java", "-Duser.timezone=Asia/Seoul", "-jar", "app.jar"]
