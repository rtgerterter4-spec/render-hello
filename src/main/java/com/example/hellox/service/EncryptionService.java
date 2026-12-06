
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
    private static final int TAG_LENGTH = 128;

    private final ObjectMapper mapper;
    private final SecureRandom secureRandom = new SecureRandom();

    public EncryptionService(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public Map<String, Object> encrypt(Object data, String password) throws Exception {
        if (password == null || password.isEmpty()) throw new IllegalArgumentException("Encryption password is empty");
        return encryptData(mapper.writeValueAsBytes(data), password, null);
    }

    public Map<String, Object> encryptBytes(byte[] data, String password, String contentType) throws Exception {
        if (password == null || password.isEmpty()) throw new IllegalArgumentException("Encryption password is empty");
        if (data == null || data.length == 0) throw new IllegalArgumentException("Image data is empty");
        return encryptData(data, password, contentType);
    }

    private Map<String, Object> encryptData(byte[] data, String password, String contentType) throws Exception {
        byte[] salt = new byte[SALT_LENGTH];
        byte[] iv = new byte[IV_LENGTH];
        secureRandom.nextBytes(salt);
        secureRandom.nextBytes(iv);

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(password.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));

        int hLen = mac.getMacLength();
        byte[] aesKey = new byte[KEY_LENGTH];

        for (int block = 1, offset = 0; offset < KEY_LENGTH; block++) {
            byte[] u = mac.doFinal(ByteBuffer.allocate(SALT_LENGTH + 4).put(salt).putInt(block).array());
            byte[] t = u.clone();

            for (int i = 1; i < ITERATIONS; i++) {
                u = mac.doFinal(u);
                for (int j = 0; j < hLen; j++) t[j] ^= u[j];
            }

            int copyLength = Math.min(hLen, KEY_LENGTH - offset);
            System.arraycopy(t, 0, aesKey, offset, copyLength);
            offset += copyLength;
        }

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(aesKey, "AES"), new GCMParameterSpec(TAG_LENGTH, iv));

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("algorithm", "AES-256-GCM");
        result.put("kdf", "PBKDF2-HMAC-SHA256");
        result.put("iterations", ITERATIONS);
        result.put("salt", Base64.getEncoder().encodeToString(salt));
        result.put("iv", Base64.getEncoder().encodeToString(iv));
        result.put("ciphertext", Base64.getEncoder().encodeToString(cipher.doFinal(data)));
        if (contentType != null) result.put("contentType", contentType);

        return result;
    }
}
