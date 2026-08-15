package com.gitpulse.client;

import com.gitpulse.config.GithubProperties;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Thin wrapper around the GitHub REST API. Mirrors services/github_service.py
 * from the original FastAPI backend.
 */
@Component
public class GithubClient {

    private static final Pattern LAST_PAGE = Pattern.compile("[?&]page=(\\d+)>;\\s*rel=\"last\"");

    private final WebClient http;
    private final GithubProperties props;

    public GithubClient(WebClient githubWebClient, GithubProperties props) {
        this.http = githubWebClient;
        this.props = props;
    }

    // ── generic paginator ────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> paginate(String path, Map<String, String> extraParams) {
        List<Map<String, Object>> results = new ArrayList<>();
        int page = 1;
        while (true) {
            final int p = page;
            WebClient.RequestHeadersSpec<?> req = http.get().uri(uriBuilder -> {
                uriBuilder.path(path).queryParam("per_page", 100).queryParam("page", p);
                if (extraParams != null) {
                    extraParams.forEach(uriBuilder::queryParam);
                }
                return uriBuilder.build();
            });
            List<Map> data = req.retrieve().bodyToMono(List.class).block();
            if (data == null || data.isEmpty()) break;
            for (Object o : data) results.add((Map<String, Object>) o);
            page++;
        }
        return results;
    }

    public List<Map<String, Object>> fetchAllFollowers() {
        return paginate("/users/" + props.getUsername() + "/followers", null);
    }

    public List<Map<String, Object>> fetchAllFollowing() {
        return paginate("/user/following", null);
    }

    public Map<String, Object> fetchUserByLogin(String login) {
        try {
            return http.get().uri("/users/{login}", login).retrieve()
                    .bodyToMono(Map.class).block();
        } catch (WebClientResponseException e) {
            if (e.getStatusCode() == HttpStatusCode.valueOf(404)) return null;
            throw e;
        }
    }

    public Map<String, Object> fetchMyProfile() {
        Map<String, Object> p = http.get().uri("/user").retrieve().bodyToMono(Map.class).block();
        if (p == null) return Map.of();

        String blog = String.valueOf(p.getOrDefault("blog", "")).trim();
        if (blog.equals("null")) blog = "";
        if (!blog.isEmpty() && !blog.startsWith("http://") && !blog.startsWith("https://")) {
            blog = "https://" + blog;
        }

        Map<String, Object> out = new java.util.LinkedHashMap<>();
        out.put("login", p.get("login"));
        out.put("name", p.get("name") != null ? p.get("name") : p.get("login"));
        out.put("avatar_url", p.get("avatar_url"));
        out.put("html_url", p.get("html_url"));
        out.put("bio", p.get("bio"));
        out.put("public_repos", p.getOrDefault("public_repos", 0));
        out.put("followers", p.getOrDefault("followers", 0));
        out.put("following", p.getOrDefault("following", 0));
        out.put("company", orEmpty(p.get("company")));
        out.put("location", orEmpty(p.get("location")));
        out.put("blog", blog);
        out.put("email", orEmpty(p.get("email")));
        out.put("twitter_username", orEmpty(p.get("twitter_username")));
        out.put("created_at", p.get("created_at"));
        out.put("public_gists", p.getOrDefault("public_gists", 0));
        return out;
    }

    private String orEmpty(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    public List<Map<String, Object>> fetchAllRepos() {
        return paginate("/user/repos", Map.of("type", "owner", "sort", "updated", "direction", "desc"));
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> fetchRepoLanguages(String fullName) {
        Map<String, Object> res = http.get().uri("/repos/{fullName}/languages", fullName)
                .retrieve().bodyToMono(Map.class).block();
        return res == null ? Map.of() : res;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> fetchRepoTrafficViews(String fullName) {
        Map<String, Object> res = http.get().uri("/repos/{fullName}/traffic/views", fullName)
                .retrieve().bodyToMono(Map.class).block();
        return res == null ? Map.of() : res;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> fetchRepoTrafficClones(String fullName) {
        Map<String, Object> res = http.get().uri("/repos/{fullName}/traffic/clones", fullName)
                .retrieve().bodyToMono(Map.class).block();
        return res == null ? Map.of() : res;
    }

    @SuppressWarnings("unchecked")
    public int fetchRepoSubscribers(String fullName) {
        Map<String, Object> res = http.get().uri("/repos/{fullName}", fullName)
                .retrieve().bodyToMono(Map.class).block();
        if (res == null) return 0;
        Object v = res.get("subscribers_count");
        return v == null ? 0 : ((Number) v).intValue();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> fetchRepoReferrers(String fullName) {
        List<Map> res = http.get().uri("/repos/{fullName}/traffic/referrers", fullName)
                .retrieve().bodyToMono(List.class).block();
        return res == null ? List.of() : (List<Map<String, Object>>) (List<?>) res;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> fetchRepoPopularPaths(String fullName) {
        List<Map> res = http.get().uri("/repos/{fullName}/traffic/popular/paths", fullName)
                .retrieve().bodyToMono(List.class).block();
        return res == null ? List.of() : (List<Map<String, Object>>) (List<?>) res;
    }

    /**
     * Total commits on the default branch. Asking for one commit per page turns
     * the `last` link's page number into the commit count - one request instead
     * of paging through every commit.
     */
    public int fetchRepoCommitCount(String fullName) {
        try {
            var resp = http.get()
                    .uri("/repos/{fullName}/commits?per_page=1", fullName)
                    .retrieve()
                    .toEntity(List.class)
                    .block();
            if (resp == null) return 0;
            String link = resp.getHeaders().getFirst("Link");
            Integer fromLink = lastPageNumber(link);
            if (fromLink != null) return fromLink;
            List<?> body = resp.getBody();
            return body == null ? 0 : body.size();
        } catch (WebClientResponseException e) {
            // An empty repository has no commits and 409s rather than returning [].
            if (e.getStatusCode() == HttpStatusCode.valueOf(409)) return 0;
            throw e;
        }
    }

    public int fetchRepoBranchCount(String fullName) {
        var resp = http.get()
                .uri("/repos/{fullName}/branches?per_page=1", fullName)
                .retrieve()
                .toEntity(List.class)
                .block();
        if (resp == null) return 0;
        String link = resp.getHeaders().getFirst("Link");
        Integer fromLink = lastPageNumber(link);
        if (fromLink != null) return fromLink;
        List<?> body = resp.getBody();
        return body == null ? 0 : body.size();
    }

    /**
     * Weekly commit activity for the last year. GitHub answers 202 with an empty
     * body while it computes stats asynchronously; retry a few times, and return
     * null (not empty list) when it's still not ready so the caller keeps
     * whatever value it already had instead of zeroing a real number.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> fetchRepoCommitActivity(String fullName) {
        int retries = 3;
        for (int attempt = 0; attempt < retries; attempt++) {
            var resp = http.get().uri("/repos/{fullName}/stats/commit_activity", fullName)
                    .retrieve()
                    .toEntity(List.class)
                    .block();
            if (resp == null) return List.of();
            if (resp.getStatusCode().value() == 202) {
                try {
                    Thread.sleep(2000L * (attempt + 1));
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
                continue;
            }
            List<?> body = resp.getBody();
            return body == null ? List.of() : (List<Map<String, Object>>) (List<?>) body;
        }
        return null;
    }

    private Integer lastPageNumber(String linkHeader) {
        if (linkHeader == null) return null;
        Matcher m = LAST_PAGE.matcher(linkHeader);
        if (m.find()) return Integer.parseInt(m.group(1));
        return null;
    }
}
