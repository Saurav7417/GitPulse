package com.gitpulse.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Document(collection = "contributions")
public class ContributionYear {
    @Id
    private String id;
    private String username;
    private int year;
    private Instant syncedAt;
    private int totalContributions;
    private int totalCommits;
    private int totalIssues;
    private int totalPrs;
    private int totalReviews;
    private int restricted;
    private List<Map<String, Object>> weeks;

    public ContributionYear() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }
    public Instant getSyncedAt() { return syncedAt; }
    public void setSyncedAt(Instant syncedAt) { this.syncedAt = syncedAt; }
    public int getTotalContributions() { return totalContributions; }
    public void setTotalContributions(int totalContributions) { this.totalContributions = totalContributions; }
    public int getTotalCommits() { return totalCommits; }
    public void setTotalCommits(int totalCommits) { this.totalCommits = totalCommits; }
    public int getTotalIssues() { return totalIssues; }
    public void setTotalIssues(int totalIssues) { this.totalIssues = totalIssues; }
    public int getTotalPrs() { return totalPrs; }
    public void setTotalPrs(int totalPrs) { this.totalPrs = totalPrs; }
    public int getTotalReviews() { return totalReviews; }
    public void setTotalReviews(int totalReviews) { this.totalReviews = totalReviews; }
    public int getRestricted() { return restricted; }
    public void setRestricted(int restricted) { this.restricted = restricted; }
    public List<Map<String, Object>> getWeeks() { return weeks; }
    public void setWeeks(List<Map<String, Object>> weeks) { this.weeks = weeks; }
}
