# syntax=docker/dockerfile:1

# 通用后端镜像：构建任意一个 Spring Boot 模块
# 用法：docker build -f deploy/Dockerfile --build-arg MODULE=gateway -t ticket/gateway .
# 构建上下文为仓库根目录

FROM maven:3.9-eclipse-temurin-17 AS build
ARG MODULE
WORKDIR /build

# 使用阿里云 Maven 镜像加速（覆盖 Maven 全局 settings）
COPY deploy/maven/settings.xml /usr/share/maven/conf/settings.xml

# 先只拷 pom，让依赖下载层单独缓存
COPY pom.xml ./
COPY common/pom.xml common/
COPY gateway/pom.xml gateway/
COPY service-user/pom.xml service-user/
COPY service-event/pom.xml service-event/
COPY service-order/pom.xml service-order/
COPY service-pay/pom.xml service-pay/

COPY common/src common/src
COPY gateway/src gateway/src
COPY service-user/src service-user/src
COPY service-event/src service-event/src
COPY service-order/src service-order/src
COPY service-pay/src service-pay/src

# --mount=cache 缓存本地仓库，重复构建不再重新下载依赖
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -pl "${MODULE}" -am package -DskipTests

FROM eclipse-temurin:17-jre-jammy
ARG MODULE
ENV TZ=Asia/Shanghai \
    JAVA_OPTS=""
WORKDIR /app
COPY --from=build /build/${MODULE}/target/*.jar /app/app.jar
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
