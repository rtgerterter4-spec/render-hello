package com.example.hellox.controller;

import com.example.hellox.model.Post;
import com.example.hellox.service.FxTwitterService;

import java.util.ArrayList;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;

@RestController
public class PostController {
    private final FxTwitterService service;
    public PostController(FxTwitterService service){this.service=service;}
    @GetMapping("/api/posts")
    public Object getPosts(
            @RequestParam(required = false) String username,
            HttpSession session) {
        if (username == null || username.trim().isEmpty()) {
            System.out.println("username is null");
            return new ArrayList<Post>();
        }

        return service.fetchLatestPosts(username);
    }
}
