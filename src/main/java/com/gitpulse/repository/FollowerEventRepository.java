package com.gitpulse.repository;

import com.gitpulse.document.FollowerEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

public interface FollowerEventRepository extends MongoRepository<FollowerEvent, String> {
    List<FollowerEvent> findByLoginOrderByEventAtAsc(String login);
    List<FollowerEvent> findByGithubIdOrderByEventAtAsc(Long githubId);
    long countByEventType(String eventType);
}
