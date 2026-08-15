package com.gitpulse.service;

import com.gitpulse.client.GithubClient;
import com.gitpulse.client.GithubGraphQLClient;
import com.gitpulse.document.FollowingSnapshot;
import com.gitpulse.repository.FollowingSnapshotRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class FollowingService {

    private final GithubClient githubClient;
    private final GithubGraphQLClient graphQLClient;
    private final FollowingSnapshotRepository repo;
    private final MongoTemplate mongoTemplate;

    public FollowingService(GithubClient githubClient, GithubGraphQLClient graphQLClient,
                             FollowingSnapshotRepository repo, MongoTemplate mongoTemplate) {
        this.githubClient = githubClient;
        this.graphQLClient = graphQLClient;
        this.repo = repo;
        this.mongoTemplate = mongoTemplate;
    }

    @SuppressWarnings("unchecked")
    public int syncFollowing() {
        List<Map<String, Object>> raw = githubClient.fetchAllFollowing();

        long existingCount = repo.count();
        if (raw.isEmpty() && existingCount > 0) {
            throw new IllegalStateException(
                "GitHub returned 0 following but " + existingCount + " records exist - aborting to protect existing data");
        }

        repo.deleteAll();

        if (!raw.isEmpty()) {
            Instant now = Instant.now();
            List<String> logins = raw.stream().map(u -> (String) u.get("login")).collect(Collectors.toList());
            Map<String, String> names;
            try {
                names = graphQLClient.fetchUserProfiles(logins);
            } catch (Exception e) {
                names = Map.of();
            }

            List<FollowingSnapshot> docs = new java.util.ArrayList<>();
            int idx = 0;
            for (Map<String, Object> u : raw) {
                FollowingSnapshot s = new FollowingSnapshot();
                s.setGithubId(((Number) u.get("id")).longValue());
                s.setLogin((String) u.get("login"));
                s.setName(names.getOrDefault(s.getLogin(), ""));
                s.setAvatarUrl((String) u.get("avatar_url"));
                s.setHtmlUrl((String) u.get("html_url"));
                s.setCapturedAt(now);
                s.setPosition(idx++);
                docs.add(s);
            }
            repo.saveAll(docs);
        }

        return raw.size();
    }

    public Map<String, Object> getFollowing(int page, int perPage, String search) {
        Query query = new Query();
        if (search != null && !search.isBlank()) {
            query.addCriteria(Criteria.where("login").regex(search.trim(), "i"));
        }
        long total = mongoTemplate.count(query, FollowingSnapshot.class);

        query.with(org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Order.asc("position"),
                org.springframework.data.domain.Sort.Order.asc("login")));
        query.skip((long) (page - 1) * perPage).limit(perPage);
        List<FollowingSnapshot> docs = mongoTemplate.find(query, FollowingSnapshot.class);

        List<Map<String, Object>> data = docs.stream().map(this::toMap).collect(Collectors.toList());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("page", page);
        out.put("per_page", perPage);
        out.put("data", data);
        return out;
    }

    private Map<String, Object> toMap(FollowingSnapshot s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("github_id", s.getGithubId());
        m.put("login", s.getLogin());
        m.put("name", s.getName());
        m.put("avatar_url", s.getAvatarUrl());
        m.put("html_url", s.getHtmlUrl());
        m.put("captured_at", s.getCapturedAt() != null ? s.getCapturedAt().toString() : null);
        return m;
    }
}
