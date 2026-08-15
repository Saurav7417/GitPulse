package com.gitpulse.service;

import com.gitpulse.client.GithubClient;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ProfileService {

    private final GithubClient githubClient;

    public ProfileService(GithubClient githubClient) {
        this.githubClient = githubClient;
    }

    public Map<String, Object> getMyProfile() {
        return githubClient.fetchMyProfile();
    }
}
