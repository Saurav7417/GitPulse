package com.gitpulse.controller;

import com.gitpulse.service.ContributionsService;
import com.gitpulse.service.FollowerService;
import com.gitpulse.service.FollowingService;
import com.gitpulse.service.ProfileService;
import com.gitpulse.service.RepoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Mirrors routes/followers.py. */
@RestController
@RequestMapping("/api")
public class FollowersController {

    private final FollowerService followerService;
    private final FollowingService followingService;
    private final RepoService repoService;
    private final ContributionsService contributionsService;
    private final ProfileService profileService;

    public FollowersController(FollowerService followerService, FollowingService followingService,
                                RepoService repoService, ContributionsService contributionsService,
                                ProfileService profileService) {
        this.followerService = followerService;
        this.followingService = followingService;
        this.repoService = repoService;
        this.contributionsService = contributionsService;
        this.profileService = profileService;
    }

    @GetMapping("/profile")
    public ResponseEntity<?> getProfile() {
        try {
            return ResponseEntity.ok(profileService.getMyProfile());
        } catch (Exception e) {
            return error(e);
        }
    }

    @PostMapping("/sync")
    public ResponseEntity<?> triggerSync() {
        try {
            Map<String, Object> followersResult = followerService.syncFollowers();
            int followingCount = followingService.syncFollowing();
            Map<String, Object> repoResult = repoService.syncRepos();
            Map<String, Object> contribResult = contributionsService.syncContributions();

            Map<String, Object> out = new LinkedHashMap<>(followersResult);
            out.put("total_following", followingCount);
            out.put("total_repos", repoResult.get("total_repos"));
            out.put("total_contributions", contribResult.get("total_contributions"));
            return ResponseEntity.ok(out);
        } catch (Exception e) {
            return error(e);
        }
    }

    // ── Followers ──────────────────────────────────────────────────────

    @GetMapping("/followers")
    public Map<String, Object> listFollowers(@RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "30") int per_page,
                                              @RequestParam(defaultValue = "") String search) {
        return followerService.getCurrentFollowers(page, per_page, search);
    }

    @GetMapping("/followers/stats")
    public Map<String, Object> stats() {
        return followerService.getStats();
    }

    @GetMapping("/followers/unfollowed")
    public Map<String, Object> unfollowed(@RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "30") int per_page,
                                           @RequestParam(defaultValue = "") String search) {
        return followerService.getCurrentUnfollowed(page, per_page, search);
    }

    @GetMapping("/followers/{login}/history")
    public List<Map<String, Object>> followerHistory(@PathVariable String login) {
        return followerService.getFollowerHistory(login);
    }

    // ── Following ──────────────────────────────────────────────────────

    @GetMapping("/following")
    public Map<String, Object> listFollowing(@RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "30") int per_page,
                                              @RequestParam(defaultValue = "") String search) {
        return followingService.getFollowing(page, per_page, search);
    }

    private ResponseEntity<?> error(Exception e) {
        return ResponseEntity.internalServerError().body(Map.of("detail", String.valueOf(e.getMessage())));
    }
}
