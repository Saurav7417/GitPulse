package com.gitpulse.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** A "followed" or "unfollowed" event, kept forever as an audit trail. */
@Document(collection = "follower_events")
public class FollowerEvent {

    @Id
    private String id;

    private Long githubId;
    private String login;
    private String name = "";
    private String avatarUrl;
    private String htmlUrl;
    private String eventType; // "followed" | "unfollowed"
    private Instant eventAt;

    public FollowerEvent() {}

    public FollowerEvent(Long githubId, String login, String name, String avatarUrl,
                          String htmlUrl, String eventType, Instant eventAt) {
        this.githubId = githubId;
        this.login = login;
        this.name = name == null ? "" : name;
        this.avatarUrl = avatarUrl;
        this.htmlUrl = htmlUrl;
        this.eventType = eventType;
        this.eventAt = eventAt;
    }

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
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public Instant getEventAt() { return eventAt; }
    public void setEventAt(Instant eventAt) { this.eventAt = eventAt; }
}
