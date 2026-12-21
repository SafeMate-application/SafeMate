package com.aub.smd.dashboard.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.aub.smd.dashboard.config.DashboardProperties;
import com.aub.smd.dashboard.dao.DbStatsDao;
import com.aub.smd.dashboard.dto.DbHealthView;
import com.aub.smd.dashboard.dto.DbStatsSnapshot;

/**
 * Builds the database health card: a fresh probe for the numbers, plus the in-memory round-trip history.
 * <p>
 * The history lives in memory only (lost on restart): it is a "how is it right now" chart, not a record.
 * {@link DbHealthSampler} adds a point every {@code smd.dashboard.sample-interval}, so the chart fills
 * even when nobody has the page open.
 * <p>
 * Rules: a failed probe never throws to the page; it logs the error type only and shows the error state.
 */
@Service
public class DbHealthService {

    private static final Logger log = LoggerFactory.getLogger(DbHealthService.class);

    private final DbStatsDao dao;
    private final DashboardProperties properties;
    private final DbHealthViews views;
    private final Deque<LatencySample> history = new ArrayDeque<>();

    DbHealthService(DbStatsDao dao, DashboardProperties properties, Clock clock) {
        this.dao = dao;
        this.properties = properties;
        this.views = new DbHealthViews(properties, clock.getZone());
    }

    /** The card as it is now. */
    public DbHealthView overview() {
        DbStatsSnapshot snapshot = probe();
        List<LatencySample> samples = samples();
        if (snapshot == null) {
            return DbHealthView.unavailable(views.time(Instant.now()), views.latency(samples));
        }
        return views.build(snapshot, samples);
    }

    /** One history point; called by the sampler. */
    void sample() {
        probe();
    }

    private DbStatsSnapshot probe() {
        try {
            DbStatsSnapshot snapshot = dao.read();
            record(new LatencySample(snapshot.readAt(), snapshot.roundTripMs()));
            return snapshot;
        } catch (RuntimeException e) {
            log.warn("Database health probe failed: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    private synchronized void record(LatencySample sample) {
        history.addLast(sample);
        while (history.size() > properties.historySize()) {
            history.removeFirst();
        }
    }

    private synchronized List<LatencySample> samples() {
        return List.copyOf(history);
    }

    /** One round-trip measurement. */
    record LatencySample(Instant at, long ms) {
    }
}
