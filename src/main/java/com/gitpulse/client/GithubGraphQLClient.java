package com.gitpulse.client;

import com.gitpulse.config.GithubProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * GraphQL calls against api.github.com/graphql. Mirrors the GraphQL helpers in
 * services/github_service.py: contribution calendars and batched display-name
 * lookups (the REST followers/following list carries only `login`).
 */
@Component
public class GithubGraphQLClient {

    private final WebClient http;
    private final GithubProperties props;

    public GithubGraphQLClient(WebClient githubWebClient, GithubProperties props) {
        this.http = githubWebClient;
        this.props = props;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> post(String query, Map<String, Object> variables) {
        Map<String, Object> body = new HashMap<>();
        body.put("query", query);
        if (variables != null) body.put("variables", variables);
        return http.post()
                .uri("/graphql")
                .header("Accept", "application/json")
                .bodyValue(body)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
    }

    public int fetchUserCreatedYear() {
        Map<String, Object> result = post("{ viewer { createdAt } }", null);
        Map<String, Object> data = (Map<String, Object>) result.get("data");
        Map<String, Object> viewer = (Map<String, Object>) data.get("viewer");
        String created = (String) viewer.get("createdAt"); // e.g. 2019-03-15T10:30:00Z
        return Integer.parseInt(created.substring(0, 4));
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> fetchContributions(String username, Integer year) {
        String dateArgs = "";
        if (year != null) {
            dateArgs = String.format("(from: \"%d-01-01T00:00:00Z\", to: \"%d-12-31T23:59:59Z\")", year, year);
        }
        String query = "query ($login: String!) { user(login: $login) {"
                + " contributionsCollection" + dateArgs + " {"
                + "  totalCommitContributions totalIssueContributions"
                + "  totalPullRequestContributions totalPullRequestReviewContributions"
                + "  restrictedContributionsCount"
                + "  contributionCalendar { totalContributions weeks {"
                + "    contributionDays { contributionCount date weekday } } } } } }";

        Map<String, Object> result = post(query, Map.of("login", username));
        if (result.containsKey("errors")) {
            List<Map<String, Object>> errors = (List<Map<String, Object>>) result.get("errors");
            throw new RuntimeException(String.valueOf(errors.get(0).get("message")));
        }
        Map<String, Object> data = (Map<String, Object>) result.get("data");
        Map<String, Object> user = (Map<String, Object>) data.get("user");
        Map<String, Object> collection = (Map<String, Object>) user.get("contributionsCollection");
        Map<String, Object> calendar = (Map<String, Object>) collection.get("contributionCalendar");

        Map<String, Object> out = new HashMap<>();
        out.put("total_contributions", calendar.get("totalContributions"));
        out.put("total_commits", collection.get("totalCommitContributions"));
        out.put("total_issues", collection.get("totalIssueContributions"));
        out.put("total_prs", collection.get("totalPullRequestContributions"));
        out.put("total_reviews", collection.get("totalPullRequestReviewContributions"));
        out.put("restricted", collection.getOrDefault("restrictedContributionsCount", 0));
        out.put("weeks", calendar.get("weeks"));
        return out;
    }

    /**
     * Display names for many users at once via aliased queries - ~100 users per
     * request instead of one REST call per user. Returns {login: name}, skipping
     * any user whose name is unset or whose account no longer resolves.
     */
    @SuppressWarnings("unchecked")
    public Map<String, String> fetchUserProfiles(List<String> logins) {
        Map<String, String> names = new HashMap<>();
        for (int i = 0; i < logins.size(); i += 100) {
            List<String> chunk = logins.subList(i, Math.min(i + 100, logins.size()));
            StringBuilder fields = new StringBuilder();
            int n = 0;
            for (String login : chunk) {
                fields.append(String.format("u%d: user(login: \"%s\") { login name } ", n++, escape(login)));
            }
            Map<String, Object> result = post("{ " + fields + " }", null);
            Map<String, Object> data = (Map<String, Object>) result.get("data");
            if (data == null) continue;
            for (Object value : data.values()) {
                if (value == null) continue;
                Map<String, Object> user = (Map<String, Object>) value;
                Object name = user.get("name");
                Object login = user.get("login");
                if (name != null && login != null) {
                    names.put(String.valueOf(login), String.valueOf(name));
                }
            }
        }
        return names;
    }

    private String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
