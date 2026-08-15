package com.gitpulse.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One repo, one calendar day. GitHub only returns 14 days at a time; upserting
 *  by (repo, date) lets history accumulate past that window forever. */
@Document(collection = "traffic_daily")
public class TrafficDaily {
    @Id
    private String id;
    private String repo;
    private String date; // yyyy-MM-dd
    private int views;
    private int viewsUniques;
    private int clones;
    private int clonesUniques;

    public TrafficDaily() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRepo() { return repo; }
    public void setRepo(String repo) { this.repo = repo; }
    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }
    public int getViews() { return views; }
    public void setViews(int views) { this.views = views; }
    public int getViewsUniques() { return viewsUniques; }
    public void setViewsUniques(int viewsUniques) { this.viewsUniques = viewsUniques; }
    public int getClones() { return clones; }
    public void setClones(int clones) { this.clones = clones; }
    public int getClonesUniques() { return clonesUniques; }
    public void setClonesUniques(int clonesUniques) { this.clonesUniques = clonesUniques; }
}
