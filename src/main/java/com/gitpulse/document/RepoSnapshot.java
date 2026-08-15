package com.gitpulse.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One repository owned by the tracked account, refreshed on every sync. */
@Document(collection = "repo_snapshots")
public class RepoSnapshot {

    @Id
    private String id;

    @Indexed(unique = true)
    private String name;

    private String fullName;
    private String description = "";
    private String htmlUrl;
    private String homepage = "";
    private boolean isFork;
    private boolean isArchived;
    private boolean isPrivate;
    private String language = "";
    private Map<String, Object> languages = new LinkedHashMap<>();
    private List<String> topics = new ArrayList<>();
    private int stars;
    private int forks;
    private int watchers;
    private int openIssues;
    private long size;
    private String createdAt;
    private String updatedAt;
    /** Last COMMIT push, not last metadata edit - what "last updated" actually means to people. */
    private String pushedAt;
    private int commitsLastYear;
    private int commitsTotal;
    private int branches;
    // Last 14 days, straight from GitHub.
    private int trafficViewsTotal;
    private int trafficViewsUnique;
    private int trafficClonesTotal;
    private int trafficClonesUnique;
    // Everything ever recorded, accumulated day by day from traffic_daily.
    private long viewsAllTime;
    private long viewsUniquesAllTime;
    private long clonesAllTime;
    private long clonesUniquesAllTime;
    private long trafficDaysRecorded;
    private List<Map<String, Object>> referrers = new ArrayList<>();
    private List<Map<String, Object>> popularPaths = new ArrayList<>();
    private int starsSinceLastSync;
    private Instant syncedAt;

    public RepoSnapshot() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getHtmlUrl() { return htmlUrl; }
    public void setHtmlUrl(String htmlUrl) { this.htmlUrl = htmlUrl; }
    public String getHomepage() { return homepage; }
    public void setHomepage(String homepage) { this.homepage = homepage; }
    public boolean isFork() { return isFork; }
    public void setFork(boolean fork) { isFork = fork; }
    public boolean isArchived() { return isArchived; }
    public void setArchived(boolean archived) { isArchived = archived; }
    public boolean isPrivate() { return isPrivate; }
    public void setPrivate(boolean aPrivate) { isPrivate = aPrivate; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public Map<String, Object> getLanguages() { return languages; }
    public void setLanguages(Map<String, Object> languages) { this.languages = languages; }
    public List<String> getTopics() { return topics; }
    public void setTopics(List<String> topics) { this.topics = topics; }
    public int getStars() { return stars; }
    public void setStars(int stars) { this.stars = stars; }
    public int getForks() { return forks; }
    public void setForks(int forks) { this.forks = forks; }
    public int getWatchers() { return watchers; }
    public void setWatchers(int watchers) { this.watchers = watchers; }
    public int getOpenIssues() { return openIssues; }
    public void setOpenIssues(int openIssues) { this.openIssues = openIssues; }
    public long getSize() { return size; }
    public void setSize(long size) { this.size = size; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public String getPushedAt() { return pushedAt; }
    public void setPushedAt(String pushedAt) { this.pushedAt = pushedAt; }
    public int getCommitsLastYear() { return commitsLastYear; }
    public void setCommitsLastYear(int commitsLastYear) { this.commitsLastYear = commitsLastYear; }
    public int getCommitsTotal() { return commitsTotal; }
    public void setCommitsTotal(int commitsTotal) { this.commitsTotal = commitsTotal; }
    public int getBranches() { return branches; }
    public void setBranches(int branches) { this.branches = branches; }
    public int getTrafficViewsTotal() { return trafficViewsTotal; }
    public void setTrafficViewsTotal(int trafficViewsTotal) { this.trafficViewsTotal = trafficViewsTotal; }
    public int getTrafficViewsUnique() { return trafficViewsUnique; }
    public void setTrafficViewsUnique(int trafficViewsUnique) { this.trafficViewsUnique = trafficViewsUnique; }
    public int getTrafficClonesTotal() { return trafficClonesTotal; }
    public void setTrafficClonesTotal(int trafficClonesTotal) { this.trafficClonesTotal = trafficClonesTotal; }
    public int getTrafficClonesUnique() { return trafficClonesUnique; }
    public void setTrafficClonesUnique(int trafficClonesUnique) { this.trafficClonesUnique = trafficClonesUnique; }
    public long getViewsAllTime() { return viewsAllTime; }
    public void setViewsAllTime(long viewsAllTime) { this.viewsAllTime = viewsAllTime; }
    public long getViewsUniquesAllTime() { return viewsUniquesAllTime; }
    public void setViewsUniquesAllTime(long viewsUniquesAllTime) { this.viewsUniquesAllTime = viewsUniquesAllTime; }
    public long getClonesAllTime() { return clonesAllTime; }
    public void setClonesAllTime(long clonesAllTime) { this.clonesAllTime = clonesAllTime; }
    public long getClonesUniquesAllTime() { return clonesUniquesAllTime; }
    public void setClonesUniquesAllTime(long clonesUniquesAllTime) { this.clonesUniquesAllTime = clonesUniquesAllTime; }
    public long getTrafficDaysRecorded() { return trafficDaysRecorded; }
    public void setTrafficDaysRecorded(long trafficDaysRecorded) { this.trafficDaysRecorded = trafficDaysRecorded; }
    public List<Map<String, Object>> getReferrers() { return referrers; }
    public void setReferrers(List<Map<String, Object>> referrers) { this.referrers = referrers; }
    public List<Map<String, Object>> getPopularPaths() { return popularPaths; }
    public void setPopularPaths(List<Map<String, Object>> popularPaths) { this.popularPaths = popularPaths; }
    public int getStarsSinceLastSync() { return starsSinceLastSync; }
    public void setStarsSinceLastSync(int starsSinceLastSync) { this.starsSinceLastSync = starsSinceLastSync; }
    public Instant getSyncedAt() { return syncedAt; }
    public void setSyncedAt(Instant syncedAt) { this.syncedAt = syncedAt; }
}
