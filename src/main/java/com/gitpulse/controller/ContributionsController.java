package com.gitpulse.controller;

import com.gitpulse.service.ContributionsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Mirrors routes/contributions.py. */
@RestController
@RequestMapping("/api")
public class ContributionsController {

    private final ContributionsService contributionsService;

    public ContributionsController(ContributionsService contributionsService) {
        this.contributionsService = contributionsService;
    }

    @PostMapping("/contributions/sync")
    public ResponseEntity<?> sync() {
        try {
            return ResponseEntity.ok(contributionsService.syncContributions());
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("detail", String.valueOf(e.getMessage())));
        }
    }

    @GetMapping("/contributions/{year}")
    public ResponseEntity<?> getYear(@PathVariable int year) {
        try {
            Map<String, Object> data = contributionsService.getYear(year);
            if (data == null) {
                return ResponseEntity.status(404).body(Map.of("detail", "No data for " + year + " - sync first"));
            }
            return ResponseEntity.ok(data);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("detail", String.valueOf(e.getMessage())));
        }
    }

    @GetMapping("/contributions")
    public ResponseEntity<?> summary() {
        try {
            return ResponseEntity.ok(contributionsService.getSummary());
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("detail", String.valueOf(e.getMessage())));
        }
    }
}
