
package com.example.hellox.controller;

import com.example.hellox.service.YouTubeDownloadService;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

@RestController
@RequestMapping("/youtube")
public class YouTubeTestController {

    private final YouTubeDownloadService youtubeService;

    public YouTubeTestController(YouTubeDownloadService youtubeService) {
        this.youtubeService = youtubeService;
    }

    /**
     * 获取频道最新10个公开视频
     */
    @GetMapping("/videos")
    public List<Map<String, String>> getVideos(
            @RequestParam String channel) throws Exception {
        return youtubeService.getLatestPublicVideos(channel);
//
//        List<Map<String, String>> result = new java.util.ArrayList<>();
//
//        for (JsonNode video : videos) {
//            Map<String, String> item = new LinkedHashMap<>();
//
//            item.put("id", video.path("id").asText());
//            item.put("title", video.path("title").asText());
//            item.put("uploadDate", video.path("upload_date").asText());
//            item.put("url", video.path("webpage_url").asText());
//
//            result.add(item);
//        }
//
//        return result;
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
