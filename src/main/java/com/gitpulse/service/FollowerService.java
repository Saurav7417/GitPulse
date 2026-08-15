package com.gitpulse.service;

import com.gitpulse.client.GithubClient;
import com.gitpulse.client.GithubGraphQLClient;
import com.gitpulse.document.FollowerEvent;
import com.gitpulse.document.FollowerSnapshot;
import com.gitpulse.repository.FollowerEventRepository;
import com.gitpulse.repository.FollowerSnapshotRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Mirrors services/follower_service.py. Identity is keyed on the immutable
 * GitHub numeric id, not login - so a username change never looks like an
 * unfollow-then-refollow.
 */
@Service
public class FollowerService {

    private static final Logger log = LoggerFactory.getLogger(FollowerService.class);
    private static final Pattern AVATAR_ID = Pattern.compile("avatars\\.githubusercontent\\.com/u/(\\d+)");

    private final GithubClient githubClient;
    private final GithubGraphQLClient graphQLClient;
    private final FollowerSnapshotRepository snapshotRepo;
    private final FollowerEventRepository eventRepo;
    private final MongoTemplate mongoTemplate;

    public FollowerService(GithubClient githubClient, GithubGraphQLClient graphQLClient,
                            FollowerSnapshotRepository snapshotRepo, FollowerEventRepository eventRepo,
                            MongoTemplate mongoTemplate) {
        this.githubClient = githubClient;
        this.graphQLClient = graphQLClient;
        this.snapshotRepo = snapshotRepo;
        this.eventRepo = eventRepo;
        this.mongoTemplate = mongoTemplate;
    }

    private Long idFromAvatar(String avatarUrl) {
        if (avatarUrl == null) return null;
        Matcher m = AVATAR_ID.matcher(avatarUrl);
        return m.find() ? Long.parseLong(m.group(1)) : null;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> syncFollowers() {
        Instant now = Instant.now();

        List<Map<String, Object>> raw = githubClient.fetchAllFollowers();
        Map<Long, Map<String, Object>> currentMap = new HashMap<>();
        Map<String, Map<String, Object>> byLogin = new HashMap<>();
        for (Map<String, Object> u : raw) {
            long id = ((Number) u.get("id")).longValue();
            currentMap.put(id, u);
            byLogin.put((String) u.get("login"), u);
        }
        Set<Long> currentIds = currentMap.keySet();

        List<FollowerSnapshot> storedDocs = snapshotRepo.findAll();

        if (currentIds.isEmpty() && !storedDocs.isEmpty()) {
            throw new IllegalStateException(
                "GitHub returned 0 followers but " + storedDocs.size() + " are stored - aborting to protect existing data");
        }

        // Backfill any legacy record missing a githubId (best effort).
        for (FollowerSnapshot doc : storedDocs) {
            if (doc.getGithubId() != null) continue;
            Long gid = null;
            Map<String, Object> byLoginUser = byLogin.get(doc.getLogin());
            if (byLoginUser != null) gid = ((Number) byLoginUser.get("id")).longValue();
            if (gid == null) gid = idFromAvatar(doc.getAvatarUrl());
            if (gid == null) {
                Map<String, Object> fetched = githubClient.fetchUserByLogin(doc.getLogin());
                if (fetched != null) gid = ((Number) fetched.get("id")).longValue();
            }
            if (gid != null) {
                doc.setGithubId(gid);
                snapshotRepo.save(doc);
            }
        }

        Map<Long, FollowerSnapshot> stored = new HashMap<>();
        List<FollowerSnapshot> unresolved = new ArrayList<>();
        for (FollowerSnapshot d : storedDocs) {
            if (d.getGithubId() != null) stored.put(d.getGithubId(), d);
            else unresolved.add(d);
        }
        Set<Long> storedIds = stored.keySet();

        Set<Long> newIds = new HashSet<>(currentIds);
        newIds.removeAll(storedIds);
        Set<Long> lostIds = new HashSet<>(storedIds);
        lostIds.removeAll(currentIds);
        boolean isFirstSync = storedDocs.isEmpty();

        // Resolve display names for new followers + anyone still unnamed.
        List<String> needsName = new ArrayList<>();
        for (Long gid : currentIds) {
            String login = (String) currentMap.get(gid).get("login");
            boolean isNew = newIds.contains(gid);
            boolean unnamed = stored.get(gid) == null || stored.get(gid).getName() == null || stored.get(gid).getName().isBlank();
            if (isNew || unnamed) needsName.add(login);
        }
        Map<String, String> names = new HashMap<>();
        if (!needsName.isEmpty()) {
            try {
                names = graphQLClient.fetchUserProfiles(needsName);
            } catch (Exception e) {
                log.warn("Could not resolve display names; falling back to logins.", e);
            }
        }

        List<FollowerEvent> events = new ArrayList<>();
        int renamed = 0;

        for (Long gid : newIds) {
            Map<String, Object> user = currentMap.get(gid);
            String login = (String) user.get("login");
            String name = names.getOrDefault(login, "");
            String avatarUrl = (String) user.get("avatar_url");
            String htmlUrl = (String) user.get("html_url");

            events.add(new FollowerEvent(gid, login, name, avatarUrl, htmlUrl, "followed", now));

            FollowerSnapshot snap = snapshotRepo.findByGithubId(gid).orElse(new FollowerSnapshot());
            snap.setGithubId(gid);
            snap.setLogin(login);
            snap.setName(name);
            snap.setAvatarUrl(avatarUrl);
            snap.setHtmlUrl(htmlUrl);
            snap.setCapturedAt(now);
            snap.setInitial(isFirstSync);
            snapshotRepo.save(snap);
        }

        // Backfill names onto existing followers without touching captured_at.
        Set<Long> intersect = new HashSet<>(currentIds);
        intersect.retainAll(storedIds);
        for (Long gid : intersect) {
            String login = (String) currentMap.get(gid).get("login");
            if (names.containsKey(login)) {
                FollowerSnapshot s = stored.get(gid);
                s.setName(names.get(login));
                snapshotRepo.save(s);
            }
        }

        // Same person, new username - refresh, no follow/unfollow event.
        for (Long gid : intersect) {
            Map<String, Object> user = currentMap.get(gid);
            String newLogin = (String) user.get("login");
            FollowerSnapshot s = stored.get(gid);
            String oldLogin = s.getLogin();
            if (Objects.equals(oldLogin, newLogin)) continue;
            renamed++;
            s.setLogin(newLogin);
            s.setAvatarUrl((String) user.get("avatar_url"));
            s.setHtmlUrl((String) user.get("html_url"));
            if (oldLogin != null && !s.getPreviousLogins().contains(oldLogin)) {
                s.getPreviousLogins().add(oldLogin);
            }
            snapshotRepo.save(s);
        }

        for (Long gid : lostIds) {
            FollowerSnapshot s = stored.get(gid);
            events.add(new FollowerEvent(gid, s.getLogin(), s.getName(), s.getAvatarUrl(), s.getHtmlUrl(), "unfollowed", now));
            snapshotRepo.delete(s);
        }

        for (FollowerSnapshot doc : unresolved) {
            events.add(new FollowerEvent(null, doc.getLogin(), doc.getName(), doc.getAvatarUrl(), doc.getHtmlUrl(), "unfollowed", now));
            snapshotRepo.delete(doc);
        }

        if (!events.isEmpty()) eventRepo.saveAll(events);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("synced_at", now.toString());
        result.put("total_followers", currentIds.size());
        result.put("new_followers", newIds.size());
        result.put("lost_followers", lostIds.size() + unresolved.size());
        result.put("renamed", renamed);
        return result;
    }

    public Map<String, Object> getCurrentFollowers(int page, int perPage, String search) {
        Query query = new Query();
        if (search != null && !search.isBlank()) {
            query.addCriteria(Criteria.where("login").regex(search.trim(), "i"));
        }
        long total = mongoTemplate.count(query, FollowerSnapshot.class);
        query.with(Sort.by(Sort.Order.desc("capturedAt"), Sort.Order.asc("login")));
        query.skip((long) (page - 1) * perPage).limit(perPage);
        List<FollowerSnapshot> docs = mongoTemplate.find(query, FollowerSnapshot.class);

        List<Map<String, Object>> data = docs.stream().map(this::toMap).collect(Collectors.toList());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("page", page);
        out.put("per_page", perPage);
        out.put("data", data);
        return out;
    }

    private Map<String, Object> toMap(FollowerSnapshot s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("github_id", s.getGithubId());
        m.put("login", s.getLogin());
        m.put("name", s.getName());
        m.put("avatar_url", s.getAvatarUrl());
        m.put("html_url", s.getHtmlUrl());
        m.put("captured_at", s.getCapturedAt() != null ? s.getCapturedAt().toString() : null);
        return m;
    }

    private Map<String, Object> eventToMap(FollowerEvent e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("github_id", e.getGithubId());
        m.put("login", e.getLogin());
        m.put("name", e.getName());
        m.put("avatar_url", e.getAvatarUrl());
        m.put("html_url", e.getHtmlUrl());
        m.put("event_type", e.getEventType());
        m.put("event_at", e.getEventAt() != null ? e.getEventAt().toString() : null);
        return m;
    }

    /** Users who unfollowed and have not re-followed, deduplicated by identity,
     *  showing only the most recent unfollow event per user. Computed in plain
     *  Java rather than a Mongo aggregation pipeline - this tracks one account's
     *  follower history, so event volume is small enough that this is simple
     *  and safe rather than a performance concern. */
    public Map<String, Object> getCurrentUnfollowed(int page, int perPage, String search) {
        List<FollowerSnapshot> currentFollowers = snapshotRepo.findAll();
        Set<Long> currentIds = currentFollowers.stream()
                .map(FollowerSnapshot::getGithubId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> currentLogins = currentFollowers.stream()
                .map(FollowerSnapshot::getLogin).filter(Objects::nonNull).collect(Collectors.toSet());

        Query query = new Query(Criteria.where("eventType").is("unfollowed"));
        if (search != null && !search.isBlank()) {
            query.addCriteria(Criteria.where("login").regex(search.trim(), "i"));
        }
        query.with(Sort.by(Sort.Order.desc("eventAt"), Sort.Order.asc("login")));
        List<FollowerEvent> unfollowEvents = mongoTemplate.find(query, FollowerEvent.class);

        // Most recent unfollow event per identity (githubId, falling back to login).
        Map<String, FollowerEvent> latestByIdentity = new LinkedHashMap<>();
        for (FollowerEvent e : unfollowEvents) {
            String key = e.getGithubId() != null ? "id:" + e.getGithubId() : "login:" + e.getLogin();
            latestByIdentity.putIfAbsent(key, e); // already sorted desc by eventAt, so first wins
        }

        List<FollowerEvent> deduped = latestByIdentity.values().stream()
                .filter(e -> e.getGithubId() == null || !currentIds.contains(e.getGithubId()))
                .filter(e -> e.getLogin() == null || !currentLogins.contains(e.getLogin()))
                .sorted(Comparator.comparing(FollowerEvent::getEventAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(FollowerEvent::getLogin, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());

        long total = deduped.size();
        int from = Math.min((page - 1) * perPage, deduped.size());
        int to = (int) Math.min((long) from + perPage, deduped.size());
        List<Map<String, Object>> data = deduped.subList(from, to).stream()
                .map(this::eventToMap).collect(Collectors.toList());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("page", page);
        out.put("per_page", perPage);
        out.put("data", data);
        return out;
    }

    public List<Map<String, Object>> getFollowerHistory(String login) {
        Optional<FollowerSnapshot> snap = snapshotRepo.findByLogin(login);
        Long gid = snap.map(FollowerSnapshot::getGithubId).orElse(null);
        if (gid == null) {
            // check previous_logins too
            Query q = new Query(Criteria.where("previousLogins").is(login));
            FollowerSnapshot bySynonym = mongoTemplate.findOne(q, FollowerSnapshot.class);
            if (bySynonym != null) gid = bySynonym.getGithubId();
        }
        if (gid == null) {
            List<FollowerEvent> byLogin = eventRepo.findByLoginOrderByEventAtAsc(login);
            if (!byLogin.isEmpty()) gid = byLogin.get(0).getGithubId();
        }

        List<FollowerEvent> events;
        if (gid != null) {
            Query q = new Query(new Criteria().orOperator(
                    Criteria.where("githubId").is(gid),
                    Criteria.where("login").is(login)
            )).with(Sort.by(Sort.Order.asc("eventAt")));
            events = mongoTemplate.find(q, FollowerEvent.class);
        } else {
            events = eventRepo.findByLoginOrderByEventAtAsc(login);
        }

        return events.stream().map(this::eventToMap).collect(Collectors.toList());
    }

    public Map<String, Object> getStats() {
        Map<String, Object> unfollowed = getCurrentUnfollowed(1, Integer.MAX_VALUE, "");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total_followers", snapshotRepo.count());
        out.put("total_followed_events", eventRepo.countByEventType("followed"));
        out.put("total_unfollowed_events", unfollowed.get("total"));
        return out;
    }
}
