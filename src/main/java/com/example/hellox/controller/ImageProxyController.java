
package com.example.hellox.controller;

import com.example.hellox.service.EncryptionService;
import com.example.hellox.service.FxTwitterService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.ResponseExtractor;
import org.springframework.http.client.ClientHttpResponse;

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
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Map;
import java.util.Locale;

@RestController
public class ImageProxyController {
    private static final int MAX_IMAGE_SIZE = 10 * 1024 * 1024;
    private static final int MAX_IMAGE_DIMENSION = 400;
    private static final float JPEG_QUALITY = 0.35f;
    private static final float PNG_COMPRESSION = 0.35f;
    private static final String USER_AGENT = "Mozilla/5.0";
    private static final String IMAGE_URL_SUFFIX = "?format=jpg&name=small";
    private static final java.util.List<String> ALLOWED_IMAGE_TYPES = Arrays.asList("image/jpeg", "image/png", "image/gif", "image/webp", "image/avif");

    private final EncryptionService encryptionService;
    private final FxTwitterService fxTwitterService;
    private final RestTemplate restTemplate;
    private final String encryptionPassword;

    public ImageProxyController(EncryptionService encryptionService, FxTwitterService fxTwitterService, RestTemplate restTemplate, @Value("${app.encryption.password}") String encryptionPassword) {
        this.encryptionService = encryptionService;
        this.fxTwitterService = fxTwitterService;
        this.restTemplate = restTemplate;
        this.encryptionPassword = encryptionPassword;
    }

    @GetMapping("/api/image")
    public ResponseEntity<Map<String, Object>> getImage(@RequestParam("url") String imageUrl) {
        String sourceUrl = fxTwitterService.getImgUrlMap().get(imageUrl);
        if (sourceUrl == null) return ResponseEntity.badRequest().build();

        try {
            ImageDownload image = restTemplate.execute(
                    sourceUrl.split("\\?")[0] + IMAGE_URL_SUFFIX,
                    HttpMethod.GET,
                    request -> request.getHeaders().set(HttpHeaders.USER_AGENT, USER_AGENT),
                    response -> {
                        if (response.getStatusCode() != HttpStatus.OK) throw new IOException("Image server returned: " + response.getStatusCode());

                        String contentType = response.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE);
                        if (contentType == null) throw new IOException("Missing image content type");

                        contentType = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
                        if (!ALLOWED_IMAGE_TYPES.contains(contentType)) throw new IOException("Unsupported image type: " + contentType);
                        if (response.getHeaders().getContentLength() > MAX_IMAGE_SIZE) throw new IOException("Image too large");

                        try (InputStream input = response.getBody(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                            byte[] buffer = new byte[8192];
                            int length, total = 0;

                            while ((length = input.read(buffer)) != -1) {
                                if ((total += length) > MAX_IMAGE_SIZE) throw new IOException("Image too large");
                                output.write(buffer, 0, length);
                            }

                            return new ImageDownload(output.toByteArray(), contentType);
                        }
                    }
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setCacheControl("no-store");
            headers.set("X-Content-Type-Options", "nosniff");

            return ResponseEntity.ok().headers(headers).body(
                    encryptionService.encryptBytes(compressImage(image.bytes, image.contentType), encryptionPassword, image.contentType)
            );
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
        }
    }

    private byte[] compressImage(byte[] originalBytes, String contentType) throws Exception {
        if ("image/gif".equals(contentType) || !Arrays.asList("image/jpeg", "image/png").contains(contentType)) return originalBytes;

        BufferedImage originalImage = ImageIO.read(new ByteArrayInputStream(originalBytes));
        if (originalImage == null) return originalBytes;

        double scale = Math.min(1.0, (double) MAX_IMAGE_DIMENSION / Math.max(originalImage.getWidth(), originalImage.getHeight()));
        int targetWidth = Math.max(1, (int) Math.round(originalImage.getWidth() * scale));
        int targetHeight = Math.max(1, (int) Math.round(originalImage.getHeight() * scale));

        BufferedImage targetImage = new BufferedImage(targetWidth, targetHeight,
                "image/png".equals(contentType) && originalImage.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB
        );

        Graphics2D graphics = targetImage.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.drawImage(originalImage, 0, 0, targetWidth, targetHeight, null);
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByMIMEType(contentType);
        if (!writers.hasNext()) return originalBytes;

        ImageWriter writer = writers.next();
        try (ImageOutputStream imageOutput = ImageIO.createImageOutputStream(output)) {
            writer.setOutput(imageOutput);
            ImageWriteParam param = writer.getDefaultWriteParam();

            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality("image/jpeg".equals(contentType) ? JPEG_QUALITY : PNG_COMPRESSION);
            }

            writer.write(null, new IIOImage(targetImage, null, null), param);
            imageOutput.flush();
        } finally {
            writer.dispose();
        }

        byte[] compressedBytes = output.toByteArray();
        return compressedBytes.length < originalBytes.length ? compressedBytes : originalBytes;
    }

    private static class ImageDownload {
        private final byte[] bytes;
        private final String contentType;

        private ImageDownload(byte[] bytes, String contentType) {
            this.bytes = bytes;
            this.contentType = contentType;
        }
    }
}
