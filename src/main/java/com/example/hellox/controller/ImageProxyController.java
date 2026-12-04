
package com.example.hellox.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.concurrent.TimeUnit;

@RestController
public class ImageProxyController {

    private static final int MAX_IMAGE_SIZE = 10 * 1024 * 1024;

    @GetMapping("/api/image")
    public ResponseEntity<byte[]> getImage(
            @RequestParam("url") String imageUrl) {

        HttpURLConnection connection = null;

        try {
            // 1. 验证图片 URL
            URI uri = new URI(imageUrl);

            String host = uri.getHost();

            // 只允许 X 图片 CDN，避免任意 URL 请求造成 SSRF
            if (host == null ||
                    !(host.equalsIgnoreCase("pbs.twimg.com") ||
                            host.toLowerCase().endsWith(".twimg.com"))) {
                return ResponseEntity.badRequest().build();
            }

            // 2. 请求图片服务器
            URL url = uri.toURL();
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

            if (contentType == null ||
                    !contentType.toLowerCase().startsWith("image/")) {
                return ResponseEntity.status(
                        HttpStatus.BAD_GATEWAY
                ).build();
            }

            // 4. 限制图片大小
            int contentLength = connection.getContentLength();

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

            // 6. 将图片数据返回浏览器
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(
                    MediaType.parseMediaType(contentType)
            );
            headers.setContentLength(imageBytes.length);
            headers.setCacheControl(
                    CacheControl.maxAge(1, TimeUnit.HOURS)
            );

            return new ResponseEntity<>(
                    imageBytes,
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
