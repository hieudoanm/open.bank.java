package com.openbank.auth.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {

    @GetMapping({"/healthz", "/readyz"})
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
