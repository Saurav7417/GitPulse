package com.gitpulse.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "star_snapshots")
public class StarSnapshot {
    @Id
    private String id;
    private String repo;
    private int stars;
    private Instant capturedAt;

    public StarSnapshot() {}
    public StarSnapshot(String repo, int stars, Instant capturedAt) {
        this.repo = repo; this.stars = stars; this.capturedAt = capturedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRepo() { return repo; }
    public void setRepo(String repo) { this.repo = repo; }
    public int getStars() { return stars; }
    public void setStars(int stars) { this.stars = stars; }
    public Instant getCapturedAt() { return capturedAt; }
    public void setCapturedAt(Instant capturedAt) { this.capturedAt = capturedAt; }
}
