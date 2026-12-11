
package com.example.hellox.controller;

import com.example.hellox.model.YouTubeVideo;
import com.example.hellox.service.YouTubeDownloadService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/youtube")
public class YouTubeController {

    private static final Logger log = LoggerFactory.getLogger(YouTubeController.class);

    private final YouTubeDownloadService youtubeService;

    public YouTubeController(YouTubeDownloadService youtubeService) {
        this.youtubeService = youtubeService;
    }

    /**
     * 上传 YouTube Cookie 文件
     */
    @PostMapping("/cookies")
    public ResponseEntity<?> uploadCookies(@RequestParam("cookies") MultipartFile file) {
        try {
            if (file == null || file.isEmpty()) {
                return ResponseEntity.badRequest().body(Collections.singletonMap("success", false));
            }

            if (file.getSize() > 5 * 1024 * 1024) {
                return ResponseEntity.badRequest().body(Collections.singletonMap("success", false));
            }

            youtubeService.saveYtbCookies(file.getBytes());

            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("message", "Cookie 上传成功");
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            Map<String, Object> result = new HashMap<>();
            result.put("success", false);
            result.put("message", "Cookie 上传失败：" + e.getMessage());
            return ResponseEntity.internalServerError().body(result);
        }
    }

    /**
     * 获取频道最新10个公开视频
     */
    @GetMapping("/videos")
    public ResponseEntity<?> getVideos(@RequestParam(value = "channel", required = false) String channel) {
        if("1".equals(channel)){//test
            log.info("error 111");
            return ResponseEntity.badRequest()
                    .body(Collections.singletonMap("error ", "222"));
        }
        try {
            channel="https://www.youtube.com/@wangzhian";
            List<YouTubeVideo> videos = youtubeService.getLatestPublicVideos(channel);
            return ResponseEntity.ok(
                    Collections.singletonMap("videos", videos)
            );

        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest()
                    .body(Collections.singletonMap("error", e.getMessage()));

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Collections.singletonMap("error", "YouTube 视频查询失败：" + e.getMessage()));
        }
    }

    /**
     * 下载指定视频音频
     */
    @PostMapping("/download")
    public ResponseEntity<?> download(@RequestParam String videoId) throws Exception {
        try {
            log.info("enter download");
            byte[] audio = youtubeService.downloadAudio(videoId);
            String extension = getAudioExtension(audio);
            String contentType = null;
            switch (extension) {
                case "webm":
                    contentType = "audio/webm";
                    break;
                case "m4a":
                    contentType = "audio/mp4";
                    break;
                case "mp3":
                    contentType = "audio/mpeg";
                    break;
                case "ogg":
                    contentType = "audio/ogg";
                    break;
                default:
                    contentType = "application/octet-stream";
            }
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(contentType));
            headers.setContentLength(audio.length);
            headers.setContentDisposition(
                    ContentDisposition.attachment()
                            .filename("youtube-audio." + extension, StandardCharsets.UTF_8)
                            .build()
            );

            return new ResponseEntity<>(audio, headers, HttpStatus.OK);

        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body("音频下载失败：" + e.getMessage());
        }
    }

    /**
     * 根据音频文件头识别扩展名
     */
    public String getAudioExtension(byte[] audio) {
        if (audio == null || audio.length < 8) {
            return "bin";
        }

        // WebM
        if ((audio[0] & 0xFF) == 0x1A &&
                (audio[1] & 0xFF) == 0x45 &&
                (audio[2] & 0xFF) == 0xDF &&
                (audio[3] & 0xFF) == 0xA3) {
            return "webm";
        }

        // M4A / MP4
        if (audio[4] == 'f' && audio[5] == 't' &&
                audio[6] == 'y' && audio[7] == 'p') {
            return "m4a";
        }

        // MP3
        if ((audio[0] == 'I' && audio[1] == 'D' && audio[2] == '3') ||
                ((audio[0] & 0xFF) == 0xFF && (audio[1] & 0xE0) == 0xE0)) {
            return "mp3";
        }

        // OGG
        if (audio[0] == 'O' && audio[1] == 'g' &&
                audio[2] == 'g' && audio[3] == 'S') {
            return "ogg";
        }

        return "bin";
    }
}
