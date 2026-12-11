
package com.example.hellox.controller;

import com.example.hellox.model.YouTubeVideo;
import com.example.hellox.service.YouTubeDownloadService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/youtube")
public class YouTubeController {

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
    @GetMapping("/download")
    public String download(@RequestParam String url) throws Exception {
         byte[] data = youtubeService.downloadAudio(url);
         return "success"+data.length;
    }
}
