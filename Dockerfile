
# ==============================
# 第一阶段：Maven 编译 Java 项目
# ==============================
FROM maven:3.9.9-eclipse-temurin-8 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn -B -DskipTests package


# ==============================
# 第二阶段：Java 运行环境
# ==============================
FROM eclipse-temurin:8-jre

WORKDIR /app

# 安装 Deno（用于处理 YouTube JavaScript 挑战）
COPY --from=denoland/deno:bin /deno /usr/local/bin/deno

# 安装 FFmpeg 和必要工具
RUN apt-get update && \
    apt-get install -y --no-install-recommends \
    ffmpeg \
    curl \
    ca-certificates && \
    rm -rf /var/lib/apt/lists/*

# 安装 yt-dlp
RUN curl -fL \
    https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp_linux \
    -o /usr/local/bin/yt-dlp && \
    chmod a+rx /usr/local/bin/yt-dlp

# 创建下载目录
RUN mkdir -p /app/downloads


# 复制 Java 项目
COPY --from=build /app/target/hello-x-reader-1.0.0.jar app.jar

# 检查安装结果
RUN yt-dlp --version && \
    deno --version && \
    ffmpeg -version

EXPOSE 8080

ENTRYPOINT ["java","-jar","/app/app.jar"]
