package com.gitpulse.repository;

import com.gitpulse.document.RepoSnapshot;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface RepoSnapshotRepository extends MongoRepository<RepoSnapshot, String> {
    Optional<RepoSnapshot> findByName(String name);
}
