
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

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.Iterator;
import java.util.Map;

@RestController
public class ImageProxyController {

    private static final int MAX_IMAGE_SIZE = 10 * 1024 * 1024;

    // 图片压缩参数

    private static final int MAX_IMAGE_DIMENSION = 400;
    private static final float JPEG_QUALITY = 0.35f;
    private static final float PNG_COMPRESSION = 0.35f;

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

            // 1. 验证图片 URL
            /*
            URI uri = new URI(imageUrl);

            String host = uri.getHost();

            // 只允许 HTTPS 和 X 图片 CDN
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || host == null
                    || uri.getUserInfo() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)
                    || !(host.equalsIgnoreCase("pbs.twimg.com")
                    || host.toLowerCase().endsWith(".twimg.com"))) {

                return ResponseEntity.badRequest().build();
            }
            */

            if (!fxTwitterService.getImgUrlMap().containsKey(imageUrl)) {
                return ResponseEntity.badRequest().build();
            }
            String curMapUrl = fxTwitterService.getImgUrlMap().get(imageUrl);
            if(!curMapUrl.contains("?")){
                curMapUrl+="?format=jpg&name=small";
            }else{
                curMapUrl=curMapUrl.split("\\?")[0]+"?format=jpg&name=small";
            }

            // 2. 请求图片服务器
            URL url = new URI(curMapUrl).toURL();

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

            // 6. 压缩图片
            imageBytes = compressImage(imageBytes, contentType);

            // 7. 使用与帖子相同的 AES-256-GCM 逻辑加密图片
            Map<String, Object> encrypted =
                    encryptionService.encryptBytes(
                            imageBytes,
                            encryptionPassword,
                            contentType
                    );

            // 8. 返回加密后的 JSON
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

    /**
     * 压缩图片
     */
    private byte[] compressImage(byte[] originalBytes, String contentType)
            throws Exception {

        // GIF 保留原始数据，避免动画丢失
        if ("image/gif".equals(contentType)) {
            return originalBytes;
        }

        // JDK 8 默认不支持 WebP 和 AVIF 的可靠编解码
        if (!("image/jpeg".equals(contentType)
                || "image/png".equals(contentType))) {
            return originalBytes;
        }

        BufferedImage originalImage = ImageIO.read(
                new ByteArrayInputStream(originalBytes)
        );

        // 无法解码时，直接返回原图
        if (originalImage == null) {
            return originalBytes;
        }

        int originalWidth = originalImage.getWidth();
        int originalHeight = originalImage.getHeight();

        // 计算缩放比例，最长边不超过 1600px
        double scale = Math.min(
                1.0,
                (double) MAX_IMAGE_DIMENSION
                        / Math.max(originalWidth, originalHeight)
        );

        int targetWidth = Math.max(
                1, (int) Math.round(originalWidth * scale)
        );

        int targetHeight = Math.max(
                1, (int) Math.round(originalHeight * scale)
        );

        // 根据图片类型创建目标图片
        int imageType;

        if ("image/png".equals(contentType)
                && originalImage.getColorModel().hasAlpha()) {
            imageType = BufferedImage.TYPE_INT_ARGB;
        } else {
            imageType = BufferedImage.TYPE_INT_RGB;
        }

        BufferedImage targetImage = new BufferedImage(
                targetWidth,
                targetHeight,
                imageType
        );

        Graphics2D graphics = targetImage.createGraphics();

        try {
            graphics.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC
            );

            graphics.setRenderingHint(
                    RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY
            );

            graphics.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            graphics.drawImage(
                    originalImage,
                    0,
                    0,
                    targetWidth,
                    targetHeight,
                    null
            );

        } finally {
            graphics.dispose();
        }

        // 根据图片格式进行编码
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        Iterator<ImageWriter> writers =
                ImageIO.getImageWritersByMIMEType(contentType);

        if (!writers.hasNext()) {
            return originalBytes;
        }

        ImageWriter writer = writers.next();

        try (ImageOutputStream imageOutput =
                     ImageIO.createImageOutputStream(output)) {

            writer.setOutput(imageOutput);

            ImageWriteParam param = writer.getDefaultWriteParam();

            if (param.canWriteCompressed()) {

                param.setCompressionMode(
                        ImageWriteParam.MODE_EXPLICIT
                );

                if ("image/jpeg".equals(contentType)) {

                    // JPEG 质量设置为 80%
                    param.setCompressionQuality(JPEG_QUALITY);

                } else if ("image/png".equals(contentType)) {

                    // PNG 使用 Deflate 压缩
                    param.setCompressionQuality(PNG_COMPRESSION);
                }
            }

            writer.write(
                    null,
                    new IIOImage(targetImage, null, null),
                    param
            );

            imageOutput.flush();

        } finally {
            writer.dispose();
        }

        byte[] compressedBytes = output.toByteArray();

        //如果压缩后反而更大，就保留原图
        if (compressedBytes.length >= originalBytes.length) {
            return originalBytes;
        }

        return compressedBytes;
    }
}
