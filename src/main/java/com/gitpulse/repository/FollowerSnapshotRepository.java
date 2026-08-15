package com.gitpulse.repository;

import com.gitpulse.document.FollowerSnapshot;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface FollowerSnapshotRepository extends MongoRepository<FollowerSnapshot, String> {
    Optional<FollowerSnapshot> findByGithubId(Long githubId);
    Optional<FollowerSnapshot> findByLogin(String login);
    Optional<FollowerSnapshot> findByLoginOrPreviousLoginsContaining(String login, String previousLogin);
    List<FollowerSnapshot> findByLoginRegex(String regex);
    long count();
}
