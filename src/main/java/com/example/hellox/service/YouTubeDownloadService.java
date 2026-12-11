
package com.example.hellox.service;

import com.example.hellox.model.YouTubeVideo;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.io.IOUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.thymeleaf.util.StringUtils;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Service
public class YouTubeDownloadService {

    private static final Logger log = LoggerFactory.getLogger(YouTubeDownloadService.class);
    private static final String YT_DLP = "/usr/local/bin/yt-dlp";
//    private static final String YT_DLP = "D:\\Program Files\\yt-dlp.exe";
    private static final ObjectMapper objectMapper = new ObjectMapper();

    private byte[] ytbCookies = null;

    /**
     * 获取频道最新10条公开视频
     *
     * @param channelUrl 频道地址
     */
    /**
     * 查询频道最新的公开视频
     */
    public List<YouTubeVideo> getLatestPublicVideos(String channelUrl) throws Exception {
        if (ytbCookies==null) {
            throw new IllegalStateException("请先上传 YouTube Cookie 文件");
        }

        if (channelUrl == null || channelUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("请配置或传入 YouTube 频道地址");
        }

        URI uri = URI.create(channelUrl);
        if (!("http".equalsIgnoreCase(uri.getScheme()) ||
                "https".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null) {
            throw new IllegalArgumentException("YouTube 频道地址不正确");
        }

        if (!channelUrl.endsWith("/videos")) {
            channelUrl = channelUrl.replaceAll("/+$", "") + "/videos";
        }

        Path cookiesFile = createTempCookiesFile();

        try {
            List<String> command = Arrays.asList(
                    YT_DLP,
                    "--cookies", cookiesFile.toString(),
                    "--dump-single-json",
                    "--flat-playlist",
                    "--ignore-errors",
                    "--no-warnings",
                    "--playlist-end", "30",
                    channelUrl.replaceAll("/+$", "") + "/videos"
            );

            String result = execute(command);

            JsonNode root = objectMapper.readTree(result);
            JsonNode entries = root.path("entries");

            List<YouTubeVideo> videos = new ArrayList<>();

            if (entries.isArray()) {
                for (JsonNode entry : entries) {
                    if (entry == null || entry.isNull()) {
                        continue;
                    }

                    String availability = entry.path("availability").asText("");
                    if (!StringUtils .isEmpty(availability)&&!"public".equalsIgnoreCase(availability)) {
                        continue;
                    }

                    String id = entry.path("id").asText("");
                    String title = entry.path("title").asText("");

                    if (id.isEmpty() || title.isEmpty()) {
                        continue;
                    }

                    String thumbnail = entry.path("thumbnail").asText("");
                    String publishedAt = entry.path("upload_date").asText("");
                    String description = entry.path("description").asText("");

                    Long duration = entry.hasNonNull("duration")
                            ? entry.path("duration").asLong() : null;

                    videos.add(new YouTubeVideo(
                            id,
                            title,
                            thumbnail,
                            duration,
                            publishedAt,
                            description
                    ));

                    if (videos.size() >= 10) {
                        break;
                    }
                }
            }

            return videos;

        } finally {
            Files.deleteIfExists(cookiesFile);
        }
    }

    /**
     * 创建 yt-dlp 使用的临时 Cookie 文件
     */
    public Path createTempCookiesFile() throws IOException {
        byte[] data = this.ytbCookies;

        if (data == null || data.length == 0) {
            throw new IllegalStateException("请先上传 YouTube Cookie 文件");
        }

        Path tempFile = Files.createTempFile("youtube-cookies-", ".txt");

        try {
            Files.write(tempFile, data);
            return tempFile;
        } catch (IOException e) {
            Files.deleteIfExists(tempFile);
            throw e;
        }
    }

    /**
     * 下载 YouTube 最低规格音频，直接读取到 Java 内存
     *
     * @param videoId 视频id
     */
    public byte[] downloadAudio(String videoId) throws Exception {

        Path cookieFile = createTempCookiesFile();
        log.info("YouTube Cookie 文件是否存在：{}", Files.exists(cookieFile));
        log.info("YouTube Cookie 文件大小：{} bytes", Files.size(cookieFile));
        log.info("yt-dlp Cookie 文件路径：{}", cookieFile);
        File errorFile = File.createTempFile("yt-dlp-", ".log");
        try {
            String videoUrl = "https://www.youtube.com/watch?v=" + videoId;
            List<String> command = Arrays.asList(
                    YT_DLP,
                    "--cookies", cookieFile.toString(),
                    "--js-runtimes", "deno",
                    "-f", "worstaudio",
                    "--no-playlist",
                    "--no-warnings",
                    "--no-progress",
                    "-o", "-",
                    videoUrl
            );

            long begTime = System.currentTimeMillis();
            log.info("开始下载 YouTube 音频");

            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectError(errorFile);

            Process process = builder.start();

            byte[] audioData;

            try (InputStream input = process.getInputStream()) {
                audioData = IOUtils.toByteArray(input);
            }

            int exitCode = process.waitFor();

            log.info("音频下载完成，length={} bytes，spendTime={} ms",
                    audioData.length, System.currentTimeMillis() - begTime);

            if (exitCode != 0 || audioData.length == 0) {
                throw new RuntimeException(
                        "YouTube 音频下载失败，退出码：" + exitCode +
                                "，错误信息：" +
                                new String(Files.readAllBytes(errorFile.toPath()),
                                        StandardCharsets.UTF_8)
                );
            }

            return audioData;

        } finally {
            Files.deleteIfExists(cookieFile);
            Files.deleteIfExists(errorFile.toPath());
        }
    }

    /**
     * 创建临时 Cookie 文件
     */
    private File createCookieFile(byte[] cookies) throws IOException {

        if (cookies == null || cookies.length == 0) {
            throw new IllegalArgumentException("YouTube Cookie 文件不能为空");
        }

        File cookieFile = File.createTempFile("youtube-cookies-", ".txt");

        try {
            Files.write(cookieFile.toPath(), cookies);
            return cookieFile;
        } catch (IOException e) {
            Files.deleteIfExists(cookieFile.toPath());
            throw e;
        }
    }

    /**
     * 执行外部命令
     */
    private String execute(List<String> command) throws Exception {

        File errorFile = File.createTempFile("yt-dlp-", ".log");

        try {
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectError(errorFile);

            Process process = builder.start();

            String result;

            try (InputStream input = process.getInputStream()) {
                result = new String(
                        IOUtils.toByteArray(input),
                        StandardCharsets.UTF_8
                );
            }

            int exitCode = process.waitFor();

            if (exitCode != 0) {
                throw new IOException(
                        "yt-dlp 执行失败：" +
                                new String(Files.readAllBytes(errorFile.toPath()),
                                        StandardCharsets.UTF_8)
                );
            }

            return result;

        } finally {
            Files.deleteIfExists(errorFile.toPath());
        }
    }

    public byte[] getYtbCookies() {
        return ytbCookies;
    }

    public void setYtbCookies(byte[] ytbCookies) {
        this.ytbCookies = ytbCookies;
    }

    public void saveYtbCookies(byte[] ytbCookies) {
        this.ytbCookies = ytbCookies;
    }
}
