package com.gitpulse.service;

import com.gitpulse.client.GithubClient;
import com.gitpulse.document.RepoSnapshot;
import com.gitpulse.document.StarSnapshot;
import com.gitpulse.document.TrafficDaily;
import com.gitpulse.repository.RepoSnapshotRepository;
import com.gitpulse.repository.StarSnapshotRepository;
import com.gitpulse.repository.TrafficDailyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** Mirrors services/repo_service.py. */
@Service
public class RepoService {

    private static final Logger log = LoggerFactory.getLogger(RepoService.class);

    private static final Set<String> SORT_FIELDS = Set.of(
            "name", "stars", "pushedAt", "updatedAt", "forks", "watchers",
            "branches", "commitsTotal", "commitsLastYear", "viewsAllTime", "trafficViewsTotal"
    );

    // Accept the original snake_case sort keys from the frontend too.
    private static final Map<String, String> SORT_ALIASES = Map.ofEntries(
            Map.entry("pushed_at", "pushedAt"), Map.entry("updated_at", "updatedAt"),
            Map.entry("commits_total", "commitsTotal"), Map.entry("commits_last_year", "commitsLastYear"),
            Map.entry("views_all_time", "viewsAllTime"), Map.entry("traffic_views_total", "trafficViewsTotal"),
            Map.entry("name", "name"), Map.entry("stars", "stars"), Map.entry("forks", "forks"),
            Map.entry("watchers", "watchers"), Map.entry("branches", "branches")
    );

    private final GithubClient githubClient;
    private final RepoSnapshotRepository repoRepo;
    private final StarSnapshotRepository starRepo;
    private final TrafficDailyRepository trafficRepo;
    private final MongoTemplate mongoTemplate;

    public RepoService(GithubClient githubClient, RepoSnapshotRepository repoRepo,
                        StarSnapshotRepository starRepo, TrafficDailyRepository trafficRepo,
                        MongoTemplate mongoTemplate) {
        this.githubClient = githubClient;
        this.repoRepo = repoRepo;
        this.starRepo = starRepo;
        this.trafficRepo = trafficRepo;
        this.mongoTemplate = mongoTemplate;
    }

    private void storeDailyTraffic(String repo, List<Map<String, Object>> viewsDays, List<Map<String, Object>> clonesDays) {
        Map<String, Map<String, Integer>> ops = new LinkedHashMap<>();
        if (viewsDays != null) {
            for (Map<String, Object> d : viewsDays) {
                String day = ((String) d.get("timestamp")).substring(0, 10);
                ops.computeIfAbsent(day, k -> new HashMap<>());
                ops.get(day).put("views", ((Number) d.getOrDefault("count", 0)).intValue());
                ops.get(day).put("views_uniques", ((Number) d.getOrDefault("uniques", 0)).intValue());
            }
        }
        if (clonesDays != null) {
            for (Map<String, Object> d : clonesDays) {
                String day = ((String) d.get("timestamp")).substring(0, 10);
                ops.computeIfAbsent(day, k -> new HashMap<>());
                ops.get(day).put("clones", ((Number) d.getOrDefault("count", 0)).intValue());
                ops.get(day).put("clones_uniques", ((Number) d.getOrDefault("uniques", 0)).intValue());
            }
        }
        for (var entry : ops.entrySet()) {
            String day = entry.getKey();
            Map<String, Integer> vals = entry.getValue();
            TrafficDaily doc = trafficRepo.findByRepoAndDate(repo, day).orElse(new TrafficDaily());
            doc.setRepo(repo);
            doc.setDate(day);
            doc.setViews(vals.getOrDefault("views", doc.getViews()));
            doc.setViewsUniques(vals.getOrDefault("views_uniques", doc.getViewsUniques()));
            doc.setClones(vals.getOrDefault("clones", doc.getClones()));
            doc.setClonesUniques(vals.getOrDefault("clones_uniques", doc.getClonesUniques()));
            trafficRepo.save(doc);
        }
    }

    private Map<String, Long> lifetimeTraffic(String repo) {
        List<TrafficDaily> days = trafficRepo.findByRepoOrderByDateAsc(repo);
        Map<String, Long> out = new LinkedHashMap<>();
        long views = 0, viewsU = 0, clones = 0, clonesU = 0;
        for (TrafficDaily d : days) {
            views += d.getViews();
            viewsU += d.getViewsUniques();
            clones += d.getClones();
            clonesU += d.getClonesUniques();
        }
        out.put("views", views);
        out.put("views_uniques", viewsU);
        out.put("clones", clones);
        out.put("clones_uniques", clonesU);
        out.put("days", (long) days.size());
        return out;
    }

    public List<Map<String, Object>> getTrafficSeries(String repo) {
        List<TrafficDaily> days = trafficRepo.findByRepoOrderByDateAsc(repo);
        return days.stream().map(d -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("repo", d.getRepo());
            m.put("date", d.getDate());
            m.put("views", d.getViews());
            m.put("views_uniques", d.getViewsUniques());
            m.put("clones", d.getClones());
            m.put("clones_uniques", d.getClonesUniques());
            return m;
        }).collect(Collectors.toList());
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> syncRepos() {
        Instant syncedAt = Instant.now();

        int trafficDenied = 0, trafficOk = 0, commitsPending = 0;

        List<Map<String, Object>> repos = githubClient.fetchAllRepos();

        for (Map<String, Object> r : repos) {
            String fullName = (String) r.get("full_name");
            String name = (String) r.get("name");

            Map<String, Object> languages;
            try {
                languages = githubClient.fetchRepoLanguages(fullName);
            } catch (Exception e) {
                languages = Map.of();
            }

            int viewsTotal = 0, viewsUnique = 0, clonesTotal = 0, clonesUnique = 0;
            try {
                Map<String, Object> vd = githubClient.fetchRepoTrafficViews(fullName);
                viewsTotal = ((Number) vd.getOrDefault("count", 0)).intValue();
                viewsUnique = ((Number) vd.getOrDefault("uniques", 0)).intValue();
                Map<String, Object> cd = githubClient.fetchRepoTrafficClones(fullName);
                clonesTotal = ((Number) cd.getOrDefault("count", 0)).intValue();
                clonesUnique = ((Number) cd.getOrDefault("uniques", 0)).intValue();
                storeDailyTraffic(name, (List<Map<String, Object>>) vd.get("views"), (List<Map<String, Object>>) cd.get("clones"));
                trafficOk++;
            } catch (WebClientResponseException e) {
                int status = e.getStatusCode().value();
                if (status == 403 || status == 404) trafficDenied++;
            } catch (Exception ignored) {
            }

            Map<String, Long> lifetime = lifetimeTraffic(name);

            RepoSnapshot prev = repoRepo.findByName(name).orElse(null);

            int commitsLastYear;
            try {
                List<Map<String, Object>> activity = githubClient.fetchRepoCommitActivity(fullName);
                if (activity == null) {
                    commitsLastYear = prev != null ? prev.getCommitsLastYear() : 0;
                    commitsPending++;
                } else {
                    commitsLastYear = activity.stream()
                            .mapToInt(w -> ((Number) w.getOrDefault("total", 0)).intValue())
                            .sum();
                }
            } catch (Exception e) {
                commitsLastYear = prev != null ? prev.getCommitsLastYear() : 0;
            }

            int commitsTotal;
            try {
                commitsTotal = githubClient.fetchRepoCommitCount(fullName);
            } catch (Exception e) {
                commitsTotal = prev != null ? prev.getCommitsTotal() : 0;
            }

            int branches;
            try {
                branches = githubClient.fetchRepoBranchCount(fullName);
            } catch (Exception e) {
                branches = prev != null ? prev.getBranches() : 0;
            }

            int watchers;
            try {
                watchers = githubClient.fetchRepoSubscribers(fullName);
            } catch (Exception e) {
                watchers = prev != null ? prev.getWatchers() : 0;
            }

            List<Map<String, Object>> referrers;
            try {
                referrers = githubClient.fetchRepoReferrers(fullName);
            } catch (Exception e) {
                referrers = List.of();
            }

            List<Map<String, Object>> popularPaths;
            try {
                popularPaths = githubClient.fetchRepoPopularPaths(fullName);
            } catch (Exception e) {
                popularPaths = List.of();
            }

            int currentStars = ((Number) r.getOrDefault("stargazers_count", 0)).intValue();
            int starsDelta = prev != null ? currentStars - prev.getStars() : 0;

            RepoSnapshot doc = prev != null ? prev : new RepoSnapshot();
            doc.setName(name);
            doc.setFullName(fullName);
            doc.setDescription((String) r.getOrDefault("description", ""));
            if (doc.getDescription() == null) doc.setDescription("");
            doc.setHtmlUrl((String) r.get("html_url"));
            doc.setHomepage((String) r.getOrDefault("homepage", ""));
            if (doc.getHomepage() == null) doc.setHomepage("");
            doc.setFork(Boolean.TRUE.equals(r.get("fork")));
            doc.setArchived(Boolean.TRUE.equals(r.get("archived")));
            doc.setPrivate(Boolean.TRUE.equals(r.get("private")));
            doc.setLanguage((String) r.getOrDefault("language", ""));
            if (doc.getLanguage() == null) doc.setLanguage("");
            doc.setLanguages(languages);
            doc.setTopics((List<String>) r.getOrDefault("topics", List.of()));
            doc.setStars(currentStars);
            doc.setForks(((Number) r.getOrDefault("forks_count", 0)).intValue());
            doc.setWatchers(watchers);
            doc.setOpenIssues(((Number) r.getOrDefault("open_issues_count", 0)).intValue());
            doc.setSize(((Number) r.getOrDefault("size", 0)).longValue());
            doc.setCreatedAt((String) r.get("created_at"));
            doc.setUpdatedAt((String) r.get("updated_at"));
            doc.setPushedAt((String) r.get("pushed_at"));
            doc.setCommitsLastYear(commitsLastYear);
            doc.setCommitsTotal(commitsTotal);
            doc.setBranches(branches);
            doc.setTrafficViewsTotal(viewsTotal);
            doc.setTrafficViewsUnique(viewsUnique);
            doc.setTrafficClonesTotal(clonesTotal);
            doc.setTrafficClonesUnique(clonesUnique);
            doc.setViewsAllTime(lifetime.get("views"));
            doc.setViewsUniquesAllTime(lifetime.get("views_uniques"));
            doc.setClonesAllTime(lifetime.get("clones"));
            doc.setClonesUniquesAllTime(lifetime.get("clones_uniques"));
            doc.setTrafficDaysRecorded(lifetime.get("days"));
            doc.setReferrers(referrers);
            doc.setPopularPaths(popularPaths);
            doc.setStarsSinceLastSync(starsDelta);
            doc.setSyncedAt(syncedAt);
            repoRepo.save(doc);

            starRepo.save(new StarSnapshot(name, currentStars, syncedAt));
        }

        List<String> currentNames = repos.stream().map(r -> (String) r.get("name")).collect(Collectors.toList());
        List<RepoSnapshot> stale = repoRepo.findAll().stream()
                .filter(d -> !currentNames.contains(d.getName()))
                .collect(Collectors.toList());
        repoRepo.deleteAll(stale);

        if (trafficDenied > 0) {
            log.warn("Traffic denied for {}/{} repos (403/404). GITHUB_TOKEN needs `public_repo` " +
                    "(or `repo` for private repos) - GitHub requires push access for the traffic API.",
                    trafficDenied, repos.size());
        }
        if (commitsPending > 0) {
            log.info("Commit stats still being computed by GitHub for {} repo(s); kept previous values.", commitsPending);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("synced_at", syncedAt.toString());
        out.put("total_repos", repos.size());
        out.put("traffic_ok", trafficOk);
        out.put("traffic_denied", trafficDenied);
        out.put("commits_pending", commitsPending);
        return out;
    }

    public Map<String, Object> getRepos(int page, int perPage, String search, String sort, String order, String visibility) {
        Query query = new Query();
        if (search != null && !search.isBlank()) {
            query.addCriteria(Criteria.where("name").regex(search, "i"));
        }
        if ("public".equals(visibility)) {
            query.addCriteria(Criteria.where("isPrivate").is(false));
        } else if ("private".equals(visibility)) {
            query.addCriteria(Criteria.where("isPrivate").is(true));
        }

        String sortField = SORT_ALIASES.getOrDefault(sort, sort);
        if (!SORT_FIELDS.contains(sortField)) sortField = "stars";
        Sort.Direction direction = "asc".equals(order) ? Sort.Direction.ASC : Sort.Direction.DESC;

        long total = mongoTemplate.count(query, RepoSnapshot.class);
        int skip = (page - 1) * perPage;

        if ("name".equals(sortField)) {
            // Case-insensitive alpha sort so "Zebra" doesn't sort before "apple".
            query.with(Sort.by(direction, "name"))
                 .collation(org.springframework.data.mongodb.core.query.Collation.of("en"));
        } else {
            query.with(Sort.by(direction, sortField).and(Sort.by(Sort.Direction.ASC, "name")));
        }
        query.skip(skip).limit(perPage);

        List<RepoSnapshot> docs = mongoTemplate.find(query, RepoSnapshot.class);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("data", docs.stream().map(this::repoToMap).collect(Collectors.toList()));
        out.put("total", total);
        out.put("page", page);
        out.put("per_page", perPage);
        return out;
    }

    public Map<String, Object> getRepo(String name) {
        return repoRepo.findByName(name).map(this::repoToMap).orElse(null);
    }

    public List<Map<String, Object>> getStarHistory(String repoName) {
        List<StarSnapshot> docs = starRepo.findByRepoOrderByCapturedAtAsc(repoName);
        if (docs.size() > 100) docs = docs.subList(docs.size() - 100, docs.size());
        return docs.stream().map(d -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("stars", d.getStars());
            m.put("captured_at", d.getCapturedAt() != null ? d.getCapturedAt().toString() : null);
            return m;
        }).collect(Collectors.toList());
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getOverview() {
        List<RepoSnapshot> all = repoRepo.findAll();
        Map<String, Object> out = new LinkedHashMap<>();
        if (all.isEmpty()) {
            out.put("total_repos", 0); out.put("public_repos", 0); out.put("private_repos", 0);
            out.put("total_stars", 0); out.put("total_forks", 0); out.put("total_watchers", 0);
            out.put("total_views", 0); out.put("total_views_unique", 0); out.put("total_clones", 0);
            out.put("total_clones_unique", 0); out.put("total_commits_year", 0); out.put("total_commits", 0);
            out.put("total_branches", 0); out.put("traffic_days_recorded", 0);
            out.put("top_languages", List.of()); out.put("most_starred", List.of());
            out.put("most_viewed", List.of()); out.put("synced_at", null);
            return out;
        }

        int totalRepos = all.size();
        long privateRepos = all.stream().filter(RepoSnapshot::isPrivate).count();
        int totalStars = all.stream().mapToInt(RepoSnapshot::getStars).sum();
        int totalForks = all.stream().mapToInt(RepoSnapshot::getForks).sum();
        int totalWatchers = all.stream().mapToInt(RepoSnapshot::getWatchers).sum();
        int totalBranches = all.stream().mapToInt(RepoSnapshot::getBranches).sum();
        int totalCommitsYear = all.stream().mapToInt(RepoSnapshot::getCommitsLastYear).sum();
        int totalCommits = all.stream().mapToInt(RepoSnapshot::getCommitsTotal).sum();

        out.put("total_repos", totalRepos);
        out.put("private_repos", privateRepos);
        out.put("public_repos", totalRepos - privateRepos);
        out.put("total_stars", totalStars);
        out.put("total_forks", totalForks);
        out.put("total_watchers", totalWatchers);
        out.put("total_branches", totalBranches);
        out.put("total_commits_year", totalCommitsYear);
        out.put("total_commits", totalCommits);

        List<TrafficDaily> allTraffic = trafficRepo.findAll();
        long totalViews = allTraffic.stream().mapToLong(TrafficDaily::getViews).sum();
        long totalViewsUnique = allTraffic.stream().mapToLong(TrafficDaily::getViewsUniques).sum();
        long totalClones = allTraffic.stream().mapToLong(TrafficDaily::getClones).sum();
        long totalClonesUnique = allTraffic.stream().mapToLong(TrafficDaily::getClonesUniques).sum();
        long daysRecorded = allTraffic.stream().map(TrafficDaily::getDate).distinct().count();

        out.put("total_views", totalViews);
        out.put("total_views_unique", totalViewsUnique);
        out.put("total_clones", totalClones);
        out.put("total_clones_unique", totalClonesUnique);
        out.put("traffic_days_recorded", daysRecorded);

        // Top languages by total bytes across all repos.
        Map<String, long[]> langAgg = new LinkedHashMap<>(); // name -> [bytes, count]
        for (RepoSnapshot r : all) {
            if (r.getLanguages() == null) continue;
            for (var e : r.getLanguages().entrySet()) {
                long bytes = ((Number) e.getValue()).longValue();
                langAgg.computeIfAbsent(e.getKey(), k -> new long[2]);
                langAgg.get(e.getKey())[0] += bytes;
                langAgg.get(e.getKey())[1] += 1;
            }
        }
        List<Map<String, Object>> topLanguages = langAgg.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0]))
                .limit(8)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("name", e.getKey());
                    m.put("bytes", e.getValue()[0]);
                    m.put("count", e.getValue()[1]);
                    return m;
                }).collect(Collectors.toList());
        out.put("top_languages", topLanguages);

        List<Map<String, Object>> mostStarred = all.stream()
                .sorted((a, b) -> Integer.compare(b.getStars(), a.getStars()))
                .limit(10).map(this::repoSummaryMap).collect(Collectors.toList());
        List<Map<String, Object>> mostViewed = all.stream()
                .sorted((a, b) -> Long.compare(b.getViewsAllTime(), a.getViewsAllTime()))
                .limit(10).map(this::repoSummaryMap).collect(Collectors.toList());
        out.put("most_starred", mostStarred);
        out.put("most_viewed", mostViewed);

        Instant latestSync = all.stream().map(RepoSnapshot::getSyncedAt).filter(Objects::nonNull)
                .max(Instant::compareTo).orElse(null);
        out.put("synced_at", latestSync != null ? latestSync.toString() : null);

        return out;
    }

    private Map<String, Object> repoSummaryMap(RepoSnapshot r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", r.getName());
        m.put("stars", r.getStars());
        m.put("forks", r.getForks());
        m.put("language", r.getLanguage());
        m.put("html_url", r.getHtmlUrl());
        m.put("description", r.getDescription());
        m.put("is_private", r.isPrivate());
        m.put("watchers", r.getWatchers());
        m.put("commits_last_year", r.getCommitsLastYear());
        m.put("commits_total", r.getCommitsTotal());
        m.put("branches", r.getBranches());
        m.put("pushed_at", r.getPushedAt());
        m.put("traffic_views_total", r.getTrafficViewsTotal());
        m.put("traffic_views_unique", r.getTrafficViewsUnique());
        m.put("views_all_time", r.getViewsAllTime());
        return m;
    }

    private Map<String, Object> repoToMap(RepoSnapshot r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", r.getName());
        m.put("full_name", r.getFullName());
        m.put("description", r.getDescription());
        m.put("html_url", r.getHtmlUrl());
        m.put("homepage", r.getHomepage());
        m.put("is_fork", r.isFork());
        m.put("is_archived", r.isArchived());
        m.put("is_private", r.isPrivate());
        m.put("language", r.getLanguage());
        m.put("languages", r.getLanguages());
        m.put("topics", r.getTopics());
        m.put("stars", r.getStars());
        m.put("forks", r.getForks());
        m.put("watchers", r.getWatchers());
        m.put("open_issues", r.getOpenIssues());
        m.put("size", r.getSize());
        m.put("created_at", r.getCreatedAt());
        m.put("updated_at", r.getUpdatedAt());
        m.put("pushed_at", r.getPushedAt());
        m.put("commits_last_year", r.getCommitsLastYear());
        m.put("commits_total", r.getCommitsTotal());
        m.put("branches", r.getBranches());
        m.put("traffic_views_total", r.getTrafficViewsTotal());
        m.put("traffic_views_unique", r.getTrafficViewsUnique());
        m.put("traffic_clones_total", r.getTrafficClonesTotal());
        m.put("traffic_clones_unique", r.getTrafficClonesUnique());
        m.put("views_all_time", r.getViewsAllTime());
        m.put("views_uniques_all_time", r.getViewsUniquesAllTime());
        m.put("clones_all_time", r.getClonesAllTime());
        m.put("clones_uniques_all_time", r.getClonesUniquesAllTime());
        m.put("traffic_days_recorded", r.getTrafficDaysRecorded());
        m.put("referrers", r.getReferrers());
        m.put("popular_paths", r.getPopularPaths());
        m.put("stars_since_last_sync", r.getStarsSinceLastSync());
        m.put("synced_at", r.getSyncedAt() != null ? r.getSyncedAt().toString() : null);
        return m;
    }
}
