package com.aub.smd.dashboard.dto;

import java.util.List;

/**
 * Everything the database health card shows.
 *
 * @param available         false when Postgres could not be read: the card shows one error state
 * @param checkedAt         time of the probe, HH:mm:ss
 * @param attentionCount    apps whose row is not plain "Connected"
 * @param connectivity      the apps again, laid out as the connectivity map
 * @param serverConnections open client connections on the whole server
 */
public record DbHealthView(
        boolean available,
        String checkedAt,
        String roundTrip,
        int connectedCount,
        int attentionCount,
        List<AppConnectionView> apps,
        ConnectivityMap connectivity,
        CapacityView capacity,
        LatencyChartView latency,
        int serverConnections,
        int serverMaxConnections) {

    /** The card when Postgres did not answer. */
    public static DbHealthView unavailable(String checkedAt, LatencyChartView latency) {
        return new DbHealthView(false, checkedAt, "", 0, 0, List.of(), null, null, latency, 0, 0);
    }
}
