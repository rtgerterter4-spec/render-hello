package com.example.hellox.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    @Value("${app.access-password:change-this-password}") private String accessPassword;
    @PostMapping("/login") public ResponseEntity<Map<String,Object>> login(@RequestBody Map<String,String> body, HttpServletRequest request) throws Exception {
        String supplied = body == null ? "" : body.getOrDefault("curSearchKey", "");
        boolean ok = MessageDigest.isEqual(accessPassword.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
        if (!ok) return ResponseEntity.status(404).build();
        HttpSession old = request.getSession(false); if(old != null) old.invalidate();
        HttpSession session = request.getSession(true); session.setAttribute("authenticated", Boolean.TRUE); session.setMaxInactiveInterval(8 * 60 * 60);
        return ResponseEntity.ok(Collections.<String,Object>singletonMap("redirect", "/feed"));
    }
    @PostMapping("/logout") public ResponseEntity<Void> logout(HttpServletRequest request) { HttpSession s=request.getSession(false); if(s!=null)s.invalidate(); return ResponseEntity.noContent().build(); }
}
