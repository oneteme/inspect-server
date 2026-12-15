package org.usf.inspect.server;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.usf.inspect.server.service.PurgeService;

import lombok.RequiredArgsConstructor;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name="inspect.server.purge.enabled", havingValue="true")
public class PurgeScheduler {
	
    private final PurgeService purgeService;

    @Scheduled(cron= "${inspect.server.purge.schedule:0 0 1 * * ?}")
    public void purge() {
        try {
            purgeService.launchPurge();
        } catch (Exception e) {
            log.warn("Purge failed: {}", e.getMessage());
        }
    }
}
