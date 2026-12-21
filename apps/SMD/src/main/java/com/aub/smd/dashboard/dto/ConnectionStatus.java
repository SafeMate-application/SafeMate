package com.aub.smd.dashboard.dto;

/**
 * State of one app's connection to its database, worst last.
 * <p>
 * Rules: each state has its own colour and words on the card; colour is never the only signal.
 */
public enum ConnectionStatus {
    /** Has open connections; busy ones below 80% of its budget. */
    CONNECTED,
    /** Busy connections at or above 80% of its budget. */
    BUSY,
    /** Its database exists but it has no open connection. */
    IDLE,
    /** Its database does not exist on this server. */
    NOT_FOUND;

    /** Theme tone of the row: safe, warn or danger (CLAUDE.md §8 pills). */
    public String tone() {
        return switch (this) {
            case CONNECTED -> "safe";
            case BUSY, IDLE -> "warn";
            case NOT_FOUND -> "danger";
        };
    }

    /** True when the row needs someone to look at it. */
    public boolean needsAttention() {
        return this != CONNECTED;
    }
}
