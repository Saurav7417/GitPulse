package com.gitpulse.scheduler;

import com.gitpulse.service.FollowerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Mirrors scheduler.py - periodically refreshes followers in the background.
 * Interval configured via github.sync-interval-minutes (SYNC_INTERVAL_MINUTES).
 */
@Component
public class SyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(SyncScheduler.class);

    private final FollowerService followerService;

    public SyncScheduler(FollowerService followerService) {
        this.followerService = followerService;
    }

    @Scheduled(fixedRateString = "#{@githubProperties.syncIntervalMinutes * 60000}",
               initialDelayString = "#{@githubProperties.syncIntervalMinutes * 60000}")
    public void scheduledFollowerSync() {
        try {
            followerService.syncFollowers();
            log.info("Scheduled follower sync completed.");
        } catch (Exception e) {
            log.error("Scheduled follower sync failed", e);
        }
    }
}
