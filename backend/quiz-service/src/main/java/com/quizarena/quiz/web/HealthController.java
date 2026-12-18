package com.quizarena.quiz.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
    @GetMapping(value = "/health", produces = "application/json")
    public String health() {
        return "{\"status\":\"UP\"}";
    }
}
