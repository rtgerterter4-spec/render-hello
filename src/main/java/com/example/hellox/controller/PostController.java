package com.example.hellox.controller;

import com.example.hellox.model.Post;
import com.example.hellox.service.FxTwitterService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PostController {
    private final FxTwitterService service;
    public PostController(FxTwitterService service){this.service=service;}
    @GetMapping("/api/posts") public List<Post> posts(){ return service.fetchLatestPosts(); }
}
