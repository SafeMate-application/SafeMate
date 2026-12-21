package com.aub.smd.dashboard.dto;

/**
 * One row of the connection list.
 *
 * @param connections open connections (a pool keeps idle ones open, so this is often the pool size)
 * @param active      busy connections: running a query right now
 * @param fillPercent width of the progress bar, 0..100 (busy connections out of the budget)
 * @param statusLabel words on the pill ("Connected", "No connection found")
 * @param hint        the hover / focus text: what this means and what to do
 */
public record AppConnectionView(
        String name,
        String description,
        String database,
        ConnectionStatus status,
        int connections,
        int active,
        int maxConnections,
        int fillPercent,
        String statusLabel,
        String hint) {
}
