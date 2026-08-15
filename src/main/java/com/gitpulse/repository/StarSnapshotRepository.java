package com.gitpulse.repository;

import com.gitpulse.document.StarSnapshot;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface StarSnapshotRepository extends MongoRepository<StarSnapshot, String> {
    List<StarSnapshot> findByRepoOrderByCapturedAtAsc(String repo);
}
