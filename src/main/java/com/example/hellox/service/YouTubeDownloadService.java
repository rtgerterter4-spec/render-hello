
package com.example.hellox.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.io.IOUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

@Service
public class YouTubeDownloadService {
    private static final Logger log = LoggerFactory.getLogger(YouTubeDownloadService.class);
//    private static final String YT_DLP = "D:\\Program Files\\yt-dlp.exe";
    private static final String YT_DLP = "/usr/local/bin/yt-dlp";
    private static final String DOWNLOAD_DIR = "D:\\youtube-test\\downloads";

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 获取频道最新10个公开视频
     */

    /**
     * 获取频道最新10条公开视频
     */

    /**
     * 获取频道最新10条公开视频
     */
    public List<Map<String, String>> getLatestPublicVideos(String channelUrl) throws Exception {

        List<String> command = Arrays.asList(
                YT_DLP,
                "--dump-single-json",
                "--flat-playlist",
                "--ignore-errors",
                "--no-warnings",
                "--playlist-end", "30",
                channelUrl.replaceAll("/+$", "") + "/videos"
        );

        String result = execute(command);
        JsonNode entries = objectMapper.readTree(result).path("entries");

        List<Map<String, String>> videos = new ArrayList<>();

        for (JsonNode video : entries) {
            String availability = video.path("availability").asText();

            // 排除会员专享、私人及其他非公开状态
            if (!"null".equals(availability)) {
                continue;
            }

            String title = video.path("title").asText();
            String url = video.path("url").asText();

            if (title.isEmpty() || url.isEmpty()) {
                continue;
            }

            Map<String, String> item = new LinkedHashMap<>();
            item.put("title", title);
            item.put("url", url);

            videos.add(item);

            if (videos.size() >= 10) {
                break;
            }
        }

        return videos;
    }



    /**
     * 下载指定视频的音频，转换为MP3
     */
    /**
     * 下载 YouTube 视频的最低规格音频
     */
    /**
     * 下载 YouTube 最低规格音频，直接读取到 Java 内存
     */
    /**
     * 下载 YouTube 最低规格音频，直接读取到 Java 内存
     */
    public byte[] downloadAudio(String videoUrl) throws Exception {
        log.info("videoUrl is "+videoUrl);
//        if(1==1){
//            log.info("test sleep");
//            Thread.sleep(10*1000);
//            return new byte[]{1,2};
//        }
        List<String> command = Arrays.asList(
                YT_DLP,
                "-f", "worstaudio",
                "--no-playlist",
                "--no-warnings",
                "--no-progress",
                "-o", "-",
                videoUrl
        );
        long begTime = System.currentTimeMillis();
        log.info("begTime is "+begTime);
        Process process = new ProcessBuilder(command).start();
        StringBuilder errorOutput = new StringBuilder();

        // 后台读取错误流，但不打印
        Thread errorThread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    errorOutput.append(line).append('\n');
                }
            } catch (IOException ignored) {
            }
        });

        errorThread.start();

        byte[] audioData;
        try (InputStream input = process.getInputStream()) {
            audioData = IOUtils.toByteArray(input);
        }
        log.info("length is "+audioData.length+";spendTime is "+(System.currentTimeMillis()-begTime));
        int exitCode = process.waitFor();
        errorThread.join();

        if (exitCode != 0 || audioData.length == 0) {
            throw new RuntimeException(
                    "YouTube 音频下载失败，退出码：" + exitCode
                            + "，错误信息：" + errorOutput
            );
        }

        return audioData;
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
            String result = new String(
                    org.apache.commons.io.IOUtils.toByteArray(process.getInputStream()),
                    StandardCharsets.UTF_8
            );

            int exitCode = process.waitFor();

            if (exitCode != 0) {
                throw new IOException(
                        "yt-dlp执行失败：" +
                                new String(Files.readAllBytes(errorFile.toPath()),
                                        StandardCharsets.UTF_8)
                );
            }

            return result;

        } finally {
            Files.deleteIfExists(errorFile.toPath());
        }
    }
}
