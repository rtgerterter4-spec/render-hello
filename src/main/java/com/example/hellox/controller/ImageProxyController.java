
package com.example.hellox.controller;

import com.example.hellox.service.EncryptionService;
import com.example.hellox.service.FxTwitterService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.Map;

@RestController
public class ImageProxyController {

    private static final int MAX_IMAGE_SIZE = 10 * 1024 * 1024;

    private final EncryptionService encryptionService;
    private final String encryptionPassword;
    private final FxTwitterService fxTwitterService;

    public ImageProxyController(
            EncryptionService encryptionService,
            FxTwitterService fxTwitterService,
            @Value("${app.encryption.password}") String encryptionPassword) {

        this.encryptionService = encryptionService;
        this.fxTwitterService = fxTwitterService;
        this.encryptionPassword = encryptionPassword;
    }

    @GetMapping("/api/image")
    public ResponseEntity<Map<String, Object>> getImage(
            @RequestParam("url") String imageUrl) {

        HttpURLConnection connection = null;

        try {
//            // 1. 验证图片 URL
//            URI uri = new URI(imageUrl);
//
//            String host = uri.getHost();
//
//            // 只允许 HTTPS 和 X 图片 CDN
//            if (!"https".equalsIgnoreCase(uri.getScheme())
//                    || host == null
//                    || uri.getUserInfo() != null
//                    || (uri.getPort() != -1 && uri.getPort() != 443)
//                    || !(host.equalsIgnoreCase("pbs.twimg.com")
//                    || host.toLowerCase().endsWith(".twimg.com"))) {
//
//                return ResponseEntity.badRequest().build();
//            }
            if(!fxTwitterService.getImgUrlMap().containsKey(imageUrl)){
                return ResponseEntity.badRequest().build();
            }

            // 2. 请求图片服务器
            URL url = new URI(fxTwitterService.getImgUrlMap().get(imageUrl)).toURL();
            connection = (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty(
                    "User-Agent", "Mozilla/5.0"
            );

            int status = connection.getResponseCode();

            if (status != 200) {
                return ResponseEntity.status(
                        HttpStatus.BAD_GATEWAY
                ).build();
            }

            // 3. 检查图片类型
            String contentType = connection.getContentType();

            if (contentType == null) {
                return ResponseEntity.status(
                        HttpStatus.BAD_GATEWAY
                ).build();
            }

            // 去掉 MIME 类型后面的参数
            contentType = contentType.split(";")[0]
                    .trim()
                    .toLowerCase();

            // 只允许常见的栅格图片格式
            if (!("image/jpeg".equals(contentType)
                    || "image/png".equals(contentType)
                    || "image/gif".equals(contentType)
                    || "image/webp".equals(contentType)
                    || "image/avif".equals(contentType))) {

                return ResponseEntity.status(
                        HttpStatus.BAD_GATEWAY
                ).build();
            }

            // 4. 限制图片大小
            long contentLength = connection.getContentLengthLong();

            if (contentLength > MAX_IMAGE_SIZE) {
                return ResponseEntity.status(
                        HttpStatus.BAD_GATEWAY
                ).build();
            }

            // 5. 读取图片二进制数据
            byte[] imageBytes;

            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output =
                         new ByteArrayOutputStream()) {

                byte[] buffer = new byte[8192];
                int length;
                int total = 0;

                while ((length = input.read(buffer)) != -1) {

                    total += length;

                    if (total > MAX_IMAGE_SIZE) {
                        return ResponseEntity.status(
                                HttpStatus.BAD_GATEWAY
                        ).build();
                    }

                    output.write(buffer, 0, length);
                }

                imageBytes = output.toByteArray();
            }

            // 6. 使用与帖子相同的 AES-256-GCM 逻辑加密图片
            Map<String, Object> encrypted =
                    encryptionService.encryptBytes(
                            imageBytes,
                            encryptionPassword,
                            contentType
                    );

            //  7. 返回加密后的 JSON
             HttpHeaders headers = new HttpHeaders();

            headers.setCacheControl("no-store");
            headers.set("X-Content-Type-Options", "nosniff");

            return new ResponseEntity<>(
                    encrypted,
                    headers,
                    HttpStatus.OK
            );

        } catch (Exception e) {
            e.printStackTrace();

            return ResponseEntity.status(
                    HttpStatus.BAD_GATEWAY
            ).build();

        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
}
