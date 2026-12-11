package com.example.hellox.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {
    @GetMapping("/") public String home(){ return "index"; }
    @GetMapping("/feed") public String feed(){ return "feed"; }
    @GetMapping("/ytb") public String ytb(){ return "ytb"; }
}
