package com.suryaa.slotwise.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/test")
public class TestController {

    @GetMapping("/profile")
    public Map<String, String> profile(Authentication authentication) {

        return Map.of(
                "message", "JWT authentication successful",
                "email", authentication.getName(),
                "role", authentication.getAuthorities()
                        .iterator().next().getAuthority()
        );
    }
}