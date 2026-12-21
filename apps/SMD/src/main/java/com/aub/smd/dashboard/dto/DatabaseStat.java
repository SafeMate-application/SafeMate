package com.aub.smd.dashboard.dto;

/**
 * One database on the Postgres server, as read from the catalog.
 *
 * @param name        database name
 * @param sizeBytes   size on disk; {@code null} when SMD may not read it (no CONNECT, no pg_read_all_stats)
 * @param connections open client connections to it right now (a pool keeps idle ones open)
 * @param active      of those, the ones running a query right now; sessions SMD may not inspect count as not busy
 */
public record DatabaseStat(String name, Long sizeBytes, int connections, int active) {
}
