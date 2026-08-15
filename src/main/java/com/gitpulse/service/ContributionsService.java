package com.gitpulse.service;

import com.gitpulse.client.GithubGraphQLClient;
import com.gitpulse.config.GithubProperties;
import com.gitpulse.document.ContributionYear;
import com.gitpulse.repository.ContributionYearRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Mirrors services/contributions_service.py - one document per calendar year. */
@Service
public class ContributionsService {

    private final GithubGraphQLClient graphQLClient;
    private final ContributionYearRepository repo;
    private final GithubProperties props;

    public ContributionsService(GithubGraphQLClient graphQLClient, ContributionYearRepository repo, GithubProperties props) {
        this.graphQLClient = graphQLClient;
        this.repo = repo;
        this.props = props;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> syncContributions() {
        Instant syncedAt = Instant.now();
        int currentYear = syncedAt.atZone(ZoneOffset.UTC).getYear();

        int createdYear;
        try {
            createdYear = graphQLClient.fetchUserCreatedYear();
        } catch (Exception e) {
            createdYear = currentYear;
        }

        int totalAllTime = 0;
        int yearsSynced = 0;

        for (int year = createdYear; year <= currentYear; year++) {
            Map<String, Object> data;
            try {
                data = graphQLClient.fetchContributions(props.getUsername(), year);
            } catch (Exception e) {
                continue;
            }
            int total = ((Number) data.get("total_contributions")).intValue();
            totalAllTime += total;

            ContributionYear doc = repo.findByUsernameAndYear(props.getUsername(), year).orElse(new ContributionYear());
            doc.setUsername(props.getUsername());
            doc.setYear(year);
            doc.setSyncedAt(syncedAt);
            doc.setTotalContributions(total);
            doc.setTotalCommits(((Number) data.get("total_commits")).intValue());
            doc.setTotalIssues(((Number) data.get("total_issues")).intValue());
            doc.setTotalPrs(((Number) data.get("total_prs")).intValue());
            doc.setTotalReviews(((Number) data.get("total_reviews")).intValue());
            doc.setRestricted(((Number) data.getOrDefault("restricted", 0)).intValue());
            doc.setWeeks((List<Map<String, Object>>) data.get("weeks"));
            repo.save(doc);
            yearsSynced++;
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("synced_at", syncedAt.toString());
        out.put("years_synced", yearsSynced);
        out.put("total_all_time", totalAllTime);
        out.put("total_contributions", totalAllTime);
        return out;
    }

    public Map<String, Object> getSummary() {
        List<ContributionYear> years = repo.findByUsernameOrderByYearDesc(props.getUsername());
        if (years.isEmpty()) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("years", List.of());
            out.put("total_all_time", 0);
            out.put("synced_at", null);
            return out;
        }

        int totalAllTime = years.stream().mapToInt(ContributionYear::getTotalContributions).sum();
        List<Map<String, Object>> yearMaps = years.stream().map(y -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("year", y.getYear());
            m.put("total_contributions", y.getTotalContributions());
            m.put("total_commits", y.getTotalCommits());
            m.put("total_issues", y.getTotalIssues());
            m.put("total_prs", y.getTotalPrs());
            m.put("total_reviews", y.getTotalReviews());
            m.put("synced_at", y.getSyncedAt() != null ? y.getSyncedAt().toString() : null);
            return m;
        }).collect(Collectors.toList());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("years", yearMaps);
        out.put("total_all_time", totalAllTime);
        out.put("synced_at", yearMaps.get(0).get("synced_at"));
        return out;
    }

    public Map<String, Object> getYear(int year) {
        return repo.findByUsernameAndYear(props.getUsername(), year).map(y -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("username", y.getUsername());
            m.put("year", y.getYear());
            m.put("synced_at", y.getSyncedAt() != null ? y.getSyncedAt().toString() : null);
            m.put("total_contributions", y.getTotalContributions());
            m.put("total_commits", y.getTotalCommits());
            m.put("total_issues", y.getTotalIssues());
            m.put("total_prs", y.getTotalPrs());
            m.put("total_reviews", y.getTotalReviews());
            m.put("restricted", y.getRestricted());
            m.put("weeks", y.getWeeks());
            return m;
        }).orElse(null);
    }
}
