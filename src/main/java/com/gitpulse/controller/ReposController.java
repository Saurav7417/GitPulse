package com.gitpulse.controller;

import com.gitpulse.service.RepoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Mirrors routes/repos.py. */
@RestController
@RequestMapping("/api")
public class ReposController {

    private final RepoService repoService;

    public ReposController(RepoService repoService) {
        this.repoService = repoService;
    }

    @PostMapping("/repos/sync")
    public ResponseEntity<?> syncRepos() {
        try {
            return ResponseEntity.ok(repoService.syncRepos());
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("detail", String.valueOf(e.getMessage())));
        }
    }

    @GetMapping("/repos/overview")
    public ResponseEntity<?> overview() {
        try {
            return ResponseEntity.ok(repoService.getOverview());
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("detail", String.valueOf(e.getMessage())));
        }
    }

    @GetMapping("/repos")
    public Map<String, Object> listRepos(@RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "30") int per_page,
                                          @RequestParam(defaultValue = "") String search,
                                          @RequestParam(defaultValue = "pushed_at") String sort,
                                          @RequestParam(defaultValue = "desc") String order,
                                          @RequestParam(defaultValue = "all") String visibility) {
        return repoService.getRepos(page, per_page, search, sort, order, visibility);
    }

    @GetMapping("/repos/{name}/traffic")
    public List<Map<String, Object>> repoTraffic(@PathVariable String name) {
        return repoService.getTrafficSeries(name);
    }

    @GetMapping("/repos/{name}/star-history")
    public List<Map<String, Object>> starHistory(@PathVariable String name) {
        return repoService.getStarHistory(name);
    }

    @GetMapping("/repos/{name}")
    public ResponseEntity<?> getRepo(@PathVariable String name) {
        Map<String, Object> repo = repoService.getRepo(name);
        if (repo == null) {
            return ResponseEntity.status(404).body(Map.of("detail", "Repository not found"));
        }
        return ResponseEntity.ok(repo);
    }
}
