package com.gitpulse.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Current follower of the tracked account. Identity lives on githubId (immutable);
 *  login is a mutable display attribute that can change on rename. */
@Document(collection = "follower_snapshots")
public class FollowerSnapshot {

    @Id
    private String id;

    @Indexed(unique = true, sparse = true)
    private Long githubId;

    @Indexed
    private String login;

    private String name = "";
    private String avatarUrl;
    private String htmlUrl;
    private Instant capturedAt;
    private boolean isInitial;
    private List<String> previousLogins = new ArrayList<>();

    public FollowerSnapshot() {}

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
    public boolean isInitial() { return isInitial; }
    public void setInitial(boolean initial) { isInitial = initial; }
    public List<String> getPreviousLogins() { return previousLogins; }
    public void setPreviousLogins(List<String> previousLogins) { this.previousLogins = previousLogins; }
}
