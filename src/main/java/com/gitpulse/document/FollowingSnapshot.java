package com.gitpulse.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Someone the tracked account follows. Rebuilt fully on every sync. */
@Document(collection = "following_snapshots")
public class FollowingSnapshot {

    @Id
    private String id;

    @Indexed(unique = true)
    private Long githubId;

    @Indexed
    private String login;

    private String name = "";
    private String avatarUrl;
    private String htmlUrl;
    private Instant capturedAt;
    private int position;

    public FollowingSnapshot() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Long getGithubId() { return githubId; }
    public void setGithubId(Long githubId) { this.githubId = githubId; }
    public String getLogin() { return login; }
    public void setLogin(String login) { this.login = login; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public String getHtmlUrl() { return htmlUrl; }
    public void setHtmlUrl(String htmlUrl) { this.htmlUrl = htmlUrl; }
    public Instant getCapturedAt() { return capturedAt; }
    public void setCapturedAt(Instant capturedAt) { this.capturedAt = capturedAt; }
    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }
}
