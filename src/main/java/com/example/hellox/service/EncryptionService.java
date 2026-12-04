package com.example.hellox.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class EncryptionService {

    private static final int ITERATIONS = 210000;
    private static final int KEY_LENGTH = 32;
    private static final int SALT_LENGTH = 16;
    private static final int IV_LENGTH = 12;

    private final ObjectMapper mapper;
    private final SecureRandom secureRandom = new SecureRandom();

    public EncryptionService(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public Map<String, Object> encrypt(Object data, String password)
            throws Exception {

        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException(
                    "Encryption password is empty"
            );
        }

        byte[] salt = new byte[SALT_LENGTH];
        byte[] iv = new byte[IV_LENGTH];

        secureRandom.nextBytes(salt);
        secureRandom.nextBytes(iv);

        byte[] passwordBytes =
                password.getBytes(StandardCharsets.UTF_8);

        byte[] aesKey = pbkdf2(
                passwordBytes,
                salt,
                ITERATIONS,
                KEY_LENGTH
        );

        byte[] plainBytes = mapper.writeValueAsBytes(data);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");

        SecretKeySpec keySpec =
                new SecretKeySpec(aesKey, "AES");

        GCMParameterSpec gcmSpec =
                new GCMParameterSpec(128, iv);

        cipher.init(
                Cipher.ENCRYPT_MODE,
                keySpec,
                gcmSpec
        );

        byte[] encryptedBytes = cipher.doFinal(plainBytes);

        Map<String, Object> result =
                new LinkedHashMap<String, Object>();

        result.put("algorithm", "AES-256-GCM");
        result.put("kdf", "PBKDF2-HMAC-SHA256");
        result.put("iterations", ITERATIONS);
        result.put("salt", Base64.getEncoder().encodeToString(salt));
        result.put("iv", Base64.getEncoder().encodeToString(iv));
        result.put(
                "ciphertext",
                Base64.getEncoder().encodeToString(encryptedBytes)
        );

        return result;
    }

    private byte[] pbkdf2(
            byte[] password,
            byte[] salt,
            int iterations,
            int keyLength) throws Exception {

        Mac mac = Mac.getInstance("HmacSHA256");

        mac.init(new SecretKeySpec(password, "HmacSHA256"));

        int hLen = mac.getMacLength();
        int blocks = (keyLength + hLen - 1) / hLen;

        byte[] derivedKey = new byte[keyLength];

        int offset = 0;

        for (int block = 1; block <= blocks; block++) {

            ByteBuffer buffer =
                    ByteBuffer.allocate(salt.length + 4);

            buffer.put(salt);
            buffer.putInt(block);

            byte[] u = mac.doFinal(buffer.array());
            byte[] t = u.clone();

            for (int i = 1; i < iterations; i++) {

                u = mac.doFinal(u);

                for (int j = 0; j < hLen; j++) {
                    t[j] ^= u[j];
                }
            }

            int copyLength =
                    Math.min(hLen, keyLength - offset);

            System.arraycopy(
                    t, 0,
                    derivedKey, offset,
                    copyLength
            );

            offset += copyLength;
        }

        return derivedKey;
    }

    public Map<String, Object> encryptBytes(
            byte[] data,
            String password,
            String contentType
    ) throws Exception {

        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Encryption password is empty");
        }

        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("Image data is empty");
        }

        byte[] salt = new byte[SALT_LENGTH];
        byte[] iv = new byte[IV_LENGTH];

        secureRandom.nextBytes(salt);
        secureRandom.nextBytes(iv);

        byte[] passwordBytes = password.getBytes(StandardCharsets.UTF_8);

        byte[] aesKey = pbkdf2(
                passwordBytes,
                salt,
                ITERATIONS,
                KEY_LENGTH
        );

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");

        SecretKeySpec keySpec = new SecretKeySpec(aesKey, "AES");
        GCMParameterSpec gcmSpec = new GCMParameterSpec(128, iv);

        cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec);

        // 直接加密图片二进制数据，不进行 JSON 序列化
        byte[] encryptedBytes = cipher.doFinal(data);

        Map<String, Object> result = new LinkedHashMap<String, Object>();

        result.put("algorithm", "AES-256-GCM");
        result.put("kdf", "PBKDF2-HMAC-SHA256");
        result.put("iterations", ITERATIONS);
        result.put("salt", Base64.getEncoder().encodeToString(salt));
        result.put("iv", Base64.getEncoder().encodeToString(iv));
        result.put("ciphertext", Base64.getEncoder().encodeToString(encryptedBytes));

        // 告诉前端解密后应该按什么图片格式展示
        result.put("contentType", contentType);

        return result;
    }
}