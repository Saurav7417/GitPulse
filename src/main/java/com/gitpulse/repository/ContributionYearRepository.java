package com.gitpulse.repository;

import com.gitpulse.document.ContributionYear;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ContributionYearRepository extends MongoRepository<ContributionYear, String> {
    List<ContributionYear> findByUsernameOrderByYearDesc(String username);
    Optional<ContributionYear> findByUsernameAndYear(String username, int year);
}
