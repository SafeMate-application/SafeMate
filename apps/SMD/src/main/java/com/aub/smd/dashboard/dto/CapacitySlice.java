package com.aub.smd.dashboard.dto;

/**
 * One database's part of the used storage.
 *
 * @param owner        app that owns it ("SMD"), or "System" / "Other"
 * @param sharePercent its share of the used bytes, 0..100 (0 when the size is hidden)
 * @param color        categorical colour (fixed order, CSS hex)
 * @param hidden       true when SMD may not read its size
 */
public record CapacitySlice(
        String database,
        String owner,
        String size,
        double sharePercent,
        String shareLabel,
        String color,
        boolean hidden) {
}
