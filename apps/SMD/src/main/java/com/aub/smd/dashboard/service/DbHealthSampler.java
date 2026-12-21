package com.aub.smd.dashboard.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Adds one point to the round-trip history every {@code smd.dashboard.sample-interval} (default 20 s).
 * <p>
 * Server-side on purpose: the page never polls, so an open dashboard does not keep a back office
 * session alive past its 5 min idle timeout (CLAUDE.md §14).
 */
@Component
class DbHealthSampler {

    private final DbHealthService service;

    DbHealthSampler(DbHealthService service) {
        this.service = service;
    }

    @Scheduled(initialDelayString = "PT5S", fixedDelayString = "${smd.dashboard.sample-interval}")
    void sample() {
        service.sample();
    }
}
