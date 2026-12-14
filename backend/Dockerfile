# ---------- Build ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
# Cache thu muc ~/.m2 giua cac lan build de khong tai lai dependency
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests

# ---------- Run ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/chemlab-backend-*.jar app.jar
EXPOSE 8888
ENTRYPOINT ["java", "-Dfile.encoding=UTF-8", "-Dsun.jnu.encoding=UTF-8", "-Duser.timezone=Asia/Ho_Chi_Minh", "-jar", "app.jar"]
