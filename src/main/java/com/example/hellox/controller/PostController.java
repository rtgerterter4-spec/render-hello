
package com.example.hellox.controller;

import com.example.hellox.model.Post;
import com.example.hellox.service.EncryptionService;
import com.example.hellox.service.FxTwitterService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
public class PostController {

    private final FxTwitterService service;
    private final EncryptionService encryptionService;

    @Value("${app.encryption.password}")
    private String encryptionPassword;

    public PostController(
            FxTwitterService service,
            EncryptionService encryptionService) {

        this.service = service;
        this.encryptionService = encryptionService;
    }

    @GetMapping("/api/posts")
    public ResponseEntity<?> getPosts(
            @RequestParam(required = false) String username,
            HttpSession session) {

        // 当前沿用原来的行为：没有用户名就返回空列表
        if (username == null || username.trim().isEmpty()) {
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(Collections.singletonMap("empty", true));
        }

        try {
            String handle = username.trim().replaceFirst("^@", "");
            handle = handle.equals("1")?"wangzhian8848"
                    :handle.equals("2")?"laozhouhengmei"
                    :handle.equals("3")?"tankman2002"
                    :handle.equals("4")?"whyyoutouzhele"
                    :handle.equals("5")?"Alex8282019"
                    :handle.equals("6")?"jianmang054A"
                    :handle.equals("7")?"DaBingJingDuo"
                    :handle;
            // 调用原有 FxTwitterService 获取帖子
            List<Post> posts = service.fetchLatestPosts(handle);
            // 加密帖子列表
            Map<String, Object> encrypted =
                    encryptionService.encrypt(posts, encryptionPassword);
            encrypted.put("total",posts.size());
            // 返回密文，不返回明文 List<Post>
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(encrypted);

        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .cacheControl(CacheControl.noStore())
                    .body(Collections.singletonMap(
                            "error", "帖子获取或加密失败"
                    ));
        }
    }
}
