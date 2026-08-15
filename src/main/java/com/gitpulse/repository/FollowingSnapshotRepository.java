package com.gitpulse.repository;

import com.gitpulse.document.FollowingSnapshot;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface FollowingSnapshotRepository extends MongoRepository<FollowingSnapshot, String> {
}
