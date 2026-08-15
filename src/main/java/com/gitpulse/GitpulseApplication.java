package com.gitpulse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * GitHub Analytics API - Spring Boot rewrite of the original FastAPI/Python service.
 * Everything in this dashboard is about a single GitHub account, configured via
 * the `github.username` property (see application.yml / GITHUB_USERNAME env var).
 */
@SpringBootApplication
@EnableScheduling
public class GitpulseApplication {
    public static void main(String[] args) {
        SpringApplication.run(GitpulseApplication.class, args);
    }
}
