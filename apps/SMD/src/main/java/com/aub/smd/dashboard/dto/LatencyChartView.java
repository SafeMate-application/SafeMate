package com.aub.smd.dashboard.dto;

import java.util.List;

/**
 * Round-trip history drawn as a small SVG line chart (viewBox 0 0 500 132).
 * <p>
 * The server computes every coordinate, so the page needs no chart library.
 *
 * @param linePath   SVG path of the line ("" when there are fewer than 2 points)
 * @param areaPath   SVG path of the soft area under the line
 * @param axisMax    top of the y axis, e.g. "200 ms"
 * @param axisMid    middle grid line label
 * @param firstTime  time of the oldest point (x axis start)
 */
public record LatencyChartView(
        String linePath,
        String areaPath,
        List<LatencyPoint> points,
        String now,
        String average,
        String peak,
        String axisMax,
        String axisMid,
        String firstTime,
        String window) {

    /** True when there is nothing to draw yet. */
    public boolean isEmpty() {
        return points.size() < 2;
    }

    /** Last point: drawn as the "now" marker. */
    public LatencyPoint last() {
        return points.isEmpty() ? null : points.get(points.size() - 1);
    }

    /**
     * One sample: its position and the hover target (a full-height column).
     *
     * @param hitX     left edge of the hover column
     * @param hitWidth width of the hover column
     */
    public record LatencyPoint(double x, double y, String ms, String time, double hitX, double hitWidth) {
    }
}
