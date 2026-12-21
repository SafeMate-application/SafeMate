package com.aub.smd.dashboard.dto;

import java.time.Instant;
import java.util.List;

/**
 * Everything one health probe read from Postgres.
 *
 * @param databases      every non-template database on the server
 * @param maxConnections the server's {@code max_connections}
 * @param roundTripMs    time of a {@code SELECT 1} on an open connection (network + server)
 * @param readAt         when the probe ran
 */
public record DbStatsSnapshot(List<DatabaseStat> databases, int maxConnections, long roundTripMs, Instant readAt) {
}
