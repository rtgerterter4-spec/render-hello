package com.example.hellox.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    @Value("${app.access-password:change-this-password}")
    private String accessPassword;

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> body, HttpServletRequest request) {
        if (!MessageDigest.isEqual(accessPassword.getBytes(StandardCharsets.UTF_8), (body == null || body.get("curSearchKey") == null ? "" : body.get("curSearchKey")).getBytes(StandardCharsets.UTF_8)))
            return ResponseEntity.status(404).build();

        Optional.ofNullable(request.getSession(false)).ifPresent(HttpSession::invalidate);
        HttpSession session = request.getSession(true);
        session.setAttribute("authenticated", Boolean.TRUE);
        session.setMaxInactiveInterval(8 * 60 * 60);

        return ResponseEntity.ok(Collections.singletonMap("redirect", "/feed"));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        Optional.ofNullable(request.getSession(false)).ifPresent(HttpSession::invalidate);
        return ResponseEntity.noContent().build();
    }
}