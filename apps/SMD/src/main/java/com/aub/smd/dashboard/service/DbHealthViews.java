package com.aub.smd.dashboard.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.aub.smd.dashboard.config.DashboardProperties;
import com.aub.smd.dashboard.dto.AppConnectionView;
import com.aub.smd.dashboard.dto.CapacitySlice;
import com.aub.smd.dashboard.dto.CapacityView;
import com.aub.smd.dashboard.dto.CapacityView.Level;
import com.aub.smd.dashboard.dto.ConnectionStatus;
import com.aub.smd.dashboard.dto.ConnectivityMap;
import com.aub.smd.dashboard.dto.DatabaseStat;
import com.aub.smd.dashboard.dto.DbHealthView;
import com.aub.smd.dashboard.dto.DbStatsSnapshot;
import com.aub.smd.dashboard.dto.LatencyChartView;
import com.aub.smd.dashboard.dto.LatencyChartView.LatencyPoint;
import com.aub.smd.dashboard.service.DbHealthService.LatencySample;

/**
 * Turns a probe and the round-trip history into the cards' view model: words, percentages, map and chart coordinates.
 * <p>
 * Pure functions (no I/O), so every rule here is unit-tested without a database.
 * <p>
 * Rules: categorical colours follow the app (config order), never its rank; status colours are only for status.
 */
class DbHealthViews {

    /** Categorical colours for the apps' databases, in config order (dataviz reference slots 1-3). */
    private static final String[] APP_COLORS = {"#257DE0", "#F47230", "#00B894"};
    private static final String SYSTEM_COLOR = "#94A3B8";
    private static final String OTHER_COLOR = "#CBD5E1";
    private static final int BUSY_PERCENT = 80;

    // Latency chart geometry (viewBox 0 0 500 132): about a half-width card's size, so labels stay ~11 px.
    static final double LEFT = 40;
    static final double RIGHT = 492;
    static final double TOP = 10;
    static final double BOTTOM = 108;
    private static final long[] NICE_MS = {10, 20, 25, 50, 100, 150, 200, 250, 300, 400, 500, 750, 1000, 2000, 2500,
            5000, 10000, 30000};

    private final DashboardProperties properties;
    private final DateTimeFormatter timeFormat;

    DbHealthViews(DashboardProperties properties, ZoneId zone) {
        this.properties = properties;
        this.timeFormat = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(zone);
    }

    DbHealthView build(DbStatsSnapshot snapshot, List<LatencySample> samples) {
        Map<String, DatabaseStat> byName = new HashMap<>();
        snapshot.databases().forEach(d -> byName.put(d.name(), d));

        List<AppConnectionView> apps = properties.apps().stream()
                .map(app -> connection(app, byName.get(app.database())))
                .toList();
        int attention = (int) apps.stream().filter(a -> a.status().needsAttention()).count();
        int connected = (int) apps.stream()
                .filter(a -> a.status() == ConnectionStatus.CONNECTED || a.status() == ConnectionStatus.BUSY)
                .count();
        int serverConnections = snapshot.databases().stream().mapToInt(DatabaseStat::connections).sum();

        return new DbHealthView(true, time(snapshot.readAt()), snapshot.roundTripMs() + " ms", connected, attention,
                apps, connectivity(apps), capacity(snapshot.databases()), latency(samples), serverConnections,
                snapshot.maxConnections());
    }

    // ---- Connectivity map ----

    private static final int ROW = 70;      // vertical step between app nodes
    private static final int FAN = 16;      // link ends spread on the Postgres node

    ConnectivityMap connectivity(List<AppConnectionView> apps) {
        int n = apps.size();
        int height = Math.max(ConnectivityMap.DB_H + 24, n * ROW + 8);
        double top = (height - (n * ROW - (ROW - ConnectivityMap.NODE_H))) / 2.0;
        double center = height / 2.0;
        List<ConnectivityMap.Link> links = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double nodeY = top + i * ROW;
            double x1 = ConnectivityMap.NODE_X + ConnectivityMap.NODE_W;
            double y1 = nodeY + ConnectivityMap.NODE_H / 2.0;
            double x2 = ConnectivityMap.DB_X;
            double y2 = center + (i - (n - 1) / 2.0) * FAN;
            double bend = (x2 - x1) / 2;
            String path = "M" + num(x1) + ' ' + num(y1) + " C" + num(x1 + bend) + ' ' + num(y1) + ' '
                    + num(x2 - bend) + ' ' + num(y2) + ' ' + num(x2) + ' ' + num(y2);
            links.add(new ConnectivityMap.Link(apps.get(i), round1(nodeY), path,
                    round1((x1 + x2) / 2), round1((y1 + y2) / 2)));
        }
        return new ConnectivityMap(height, round1(center - ConnectivityMap.DB_H / 2.0), List.copyOf(links));
    }

    // ---- Connections ----

    AppConnectionView connection(DashboardProperties.App app, DatabaseStat db) {
        int max = app.maxConnections();
        if (db == null) {
            return new AppConnectionView(app.name(), app.description(), app.database(), ConnectionStatus.NOT_FOUND,
                    0, 0, max, 0, "No connection found",
                    app.name() + " has no database (" + app.database() + ") on this server yet, so there is "
                            + "nothing to connect to. It will show here once that database is created.");
        }
        int open = db.connections();
        int busy = db.active();
        if (open == 0) {
            return new AppConnectionView(app.name(), app.description(), app.database(), ConnectionStatus.IDLE,
                    0, 0, max, 0, "No open connections",
                    "Database " + app.database() + " is ready, but " + app.name()
                            + " has no open connection right now. Check that " + app.name() + " is running.");
        }
        int percent = (int) Math.min(100, Math.round(busy * 100.0 / max));
        String detail = busy + " of " + max + " busy right now, " + open + " open on database " + app.database()
                + ". Open but idle connections are kept ready by the pool; only busy ones count toward the limit.";
        if (percent >= BUSY_PERCENT) {
            return new AppConnectionView(app.name(), app.description(), app.database(), ConnectionStatus.BUSY,
                    open, busy, max, percent, "Near its limit",
                    detail + " New requests may wait for a free connection.");
        }
        // A sliver is always visible, so "connected" never looks like an empty bar.
        return new AppConnectionView(app.name(), app.description(), app.database(), ConnectionStatus.CONNECTED,
                open, busy, max, Math.max(4, percent), "Connected", detail);
    }

    // ---- Capacity ----

    CapacityView capacity(List<DatabaseStat> databases) {
        long capacity = properties.capacity().toBytes();
        long used = 0;
        boolean partial = false;
        for (DatabaseStat d : databases) {
            if (d.sizeBytes() == null) {
                partial = true;
            } else {
                used += d.sizeBytes();
            }
        }

        double percent = capacity == 0 ? 100 : used * 100.0 / capacity;
        Level level = percent >= 100 ? Level.FULL
                : percent >= properties.criticalPercent() ? Level.CRITICAL
                : percent >= properties.warnPercent() ? Level.WARN
                : Level.OK;
        String warnAt = bytes(capacity * properties.warnPercent() / 100);
        String criticalAt = bytes(capacity * properties.criticalPercent() / 100);
        String advice = switch (level) {
            case OK -> "Plenty of room. Plan a backup before it reaches " + properties.warnPercent() + "% ("
                    + warnAt + ").";
            case WARN -> "Over " + properties.warnPercent() + "% used. Plan a backup and a clean-up soon: at "
                    + properties.criticalPercent() + "% (" + criticalAt + ") it becomes urgent.";
            case CRITICAL -> "Over " + properties.criticalPercent() + "% used. Take a backup now and free some "
                    + "space before the database fills up.";
            case FULL -> "The storage budget is used up. Take a backup and free space now: writes may start failing.";
        };
        String levelLabel = switch (level) {
            case OK -> "Healthy";
            case WARN -> "Plan a backup";
            case CRITICAL -> "Backup needed";
            case FULL -> "Full";
        };
        // A sliver is always visible when anything is used, so the meter never looks broken.
        double fill = used == 0 ? 0 : Math.min(100, Math.max(0.8, percent));

        return new CapacityView(bytes(used), bytes(capacity), bytes(Math.max(0, capacity - used)),
                percentLabel(percent), round1(fill), level, levelLabel, advice,
                properties.warnPercent(), properties.criticalPercent(), warnAt, criticalAt,
                slices(databases, used), partial);
    }

    private List<CapacitySlice> slices(List<DatabaseStat> databases, long used) {
        List<CapacitySlice> slices = new ArrayList<>();
        // Apps first (config order = colour order), then the system database, then everything else.
        List<DashboardProperties.App> apps = properties.apps();
        for (int i = 0; i < apps.size(); i++) {
            DashboardProperties.App app = apps.get(i);
            String color = APP_COLORS[Math.min(i, APP_COLORS.length - 1)];
            databases.stream().filter(d -> d.name().equals(app.database())).findFirst()
                    .ifPresent(d -> slices.add(slice(d, app.name(), color, used)));
        }
        databases.stream().filter(d -> d.name().equals("postgres")).findFirst()
                .ifPresent(d -> slices.add(slice(d, "System", SYSTEM_COLOR, used)));
        databases.stream()
                .filter(d -> !d.name().equals("postgres"))
                .filter(d -> apps.stream().noneMatch(a -> a.database().equals(d.name())))
                .forEach(d -> slices.add(slice(d, "Other", OTHER_COLOR, used)));
        return List.copyOf(slices);
    }

    private static CapacitySlice slice(DatabaseStat d, String owner, String color, long used) {
        if (d.sizeBytes() == null) {
            return new CapacitySlice(d.name(), owner, "No access", 0, "", color, true);
        }
        double share = used == 0 ? 0 : d.sizeBytes() * 100.0 / used;
        return new CapacitySlice(d.name(), owner, bytes(d.sizeBytes()), round1(share),
                Math.round(share) + "%", color, false);
    }

    // ---- Latency chart ----

    LatencyChartView latency(List<LatencySample> samples) {
        int n = samples.size();
        String window = "Every " + seconds(properties.sampleInterval().toSeconds()) + ", last "
                + properties.historySize() + " checks";
        if (n == 0) {
            return new LatencyChartView("", "", List.of(), "–", "–", "–", "", "", "", window);
        }
        long peak = samples.stream().mapToLong(LatencySample::ms).max().orElse(0);
        long sum = samples.stream().mapToLong(LatencySample::ms).sum();
        long axisMax = niceCeiling(Math.max(10, Math.round(peak * 1.15)));

        double step = n == 1 ? 0 : (RIGHT - LEFT) / (n - 1);
        List<LatencyPoint> points = new ArrayList<>(n);
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < n; i++) {
            LatencySample s = samples.get(i);
            double x = n == 1 ? RIGHT : LEFT + i * step;
            double y = BOTTOM - (Math.min(s.ms(), axisMax) / (double) axisMax) * (BOTTOM - TOP);
            double hitWidth = n == 1 ? RIGHT - LEFT : step;
            double hitX = Math.max(LEFT, x - hitWidth / 2);
            points.add(new LatencyPoint(round1(x), round1(y), s.ms() + " ms", time(s.at()), round1(hitX),
                    round1(Math.min(hitWidth, RIGHT - hitX))));
            line.append(i == 0 ? "M" : " L").append(num(x)).append(' ').append(num(y));
        }
        String linePath = n < 2 ? "" : line.toString();
        String areaPath = n < 2 ? "" : linePath + " L" + num(RIGHT) + ' ' + num(BOTTOM)
                + " L" + num(LEFT) + ' ' + num(BOTTOM) + " Z";

        return new LatencyChartView(linePath, areaPath, List.copyOf(points),
                samples.get(n - 1).ms() + " ms", Math.round((double) sum / n) + " ms", peak + " ms",
                axisMax + " ms", (axisMax / 2) + " ms", time(samples.get(0).at()), window);
    }

    static long niceCeiling(long ms) {
        for (long nice : NICE_MS) {
            if (ms <= nice) {
                return nice;
            }
        }
        return NICE_MS[NICE_MS.length - 1];
    }

    // ---- Formatting ----

    String time(Instant at) {
        return timeFormat.format(at);
    }

    /** Binary units, e.g. 8.3 MB, 6.48 GB, 6.5 GB. */
    static String bytes(long b) {
        if (b < 1024) {
            return b + " B";
        }
        if (b < 1024L * 1024) {
            return trim(String.format(Locale.ROOT, "%.1f", b / 1024.0)) + " KB";
        }
        if (b < 1024L * 1024 * 1024) {
            return trim(String.format(Locale.ROOT, "%.1f", b / (1024.0 * 1024))) + " MB";
        }
        return trim(String.format(Locale.ROOT, "%.2f", b / (1024.0 * 1024 * 1024))) + " GB";
    }

    static String percentLabel(double percent) {
        if (percent > 0 && percent < 0.1) {
            return "<0.1%";
        }
        return trim(String.format(Locale.ROOT, "%.1f", percent)) + "%";
    }

    private static String seconds(long s) {
        return s % 60 == 0 ? (s / 60) + " min" : s + " s";
    }

    private static String trim(String decimal) {
        return decimal.contains(".") ? decimal.replaceAll("0+$", "").replaceAll("\\.$", "") : decimal;
    }

    private static String num(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
