package com.gitpulse.repository;

import com.gitpulse.document.TrafficDaily;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface TrafficDailyRepository extends MongoRepository<TrafficDaily, String> {
    List<TrafficDaily> findByRepoOrderByDateAsc(String repo);
    Optional<TrafficDaily> findByRepoAndDate(String repo, String date);
}
