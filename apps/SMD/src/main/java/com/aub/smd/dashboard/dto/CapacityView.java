package com.aub.smd.dashboard.dto;

import java.util.List;

/**
 * Storage used on the Postgres server against the capacity budget.
 *
 * @param level       OK, WARN (plan a backup), CRITICAL (backup needed) or FULL
 * @param fillPercent meter width, 0..100
 * @param advice      one sentence: what the number means and the next step
 * @param partial     true when some database sizes could not be read (the total is then a minimum)
 */
public record CapacityView(
        String used,
        String capacity,
        String free,
        String percentLabel,
        double fillPercent,
        Level level,
        String levelLabel,
        String advice,
        int warnPercent,
        int criticalPercent,
        String warnAt,
        String criticalAt,
        List<CapacitySlice> slices,
        boolean partial) {

    /** The two backup thresholds in percent, for the marks on the meter. */
    public List<Integer> thresholds() {
        return List.of(warnPercent, criticalPercent);
    }

    /** Capacity state, worst last. */
    public enum Level {
        OK, WARN, CRITICAL, FULL;

        /** Theme tone: safe, warn or danger (CLAUDE.md §8 pills). */
        public String tone() {
            return switch (this) {
                case OK -> "safe";
                case WARN -> "warn";
                case CRITICAL, FULL -> "danger";
            };
        }
    }
}
