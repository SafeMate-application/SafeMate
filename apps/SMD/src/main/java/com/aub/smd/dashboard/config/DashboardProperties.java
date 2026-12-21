package com.aub.smd.dashboard.config;

import java.time.Duration;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * Database health card settings: {@code smd.dashboard.*}.
 * <p>
 * Rules: no secrets here; database names are plain identifiers (they are compared, never put into SQL).
 *
 * @param capacity        storage budget of the whole Postgres server (6.5 GB)
 * @param warnPercent     at this share of the capacity the card says "plan a backup"
 * @param criticalPercent at this share it says "backup needed"
 * @param queryTimeout    longest one stats query may run
 * @param sampleInterval  how often the latency history gets a new point
 * @param historySize     points kept in memory for the latency chart
 * @param apps            apps shown in the connection list, in display order
 */
@Validated
@ConfigurationProperties("smd.dashboard")
public record DashboardProperties(
        @NotNull DataSize capacity,
        @Min(1) @Max(100) int warnPercent,
        @Min(1) @Max(100) int criticalPercent,
        @NotNull Duration queryTimeout,
        @NotNull Duration sampleInterval,
        @Min(2) @Max(500) int historySize,
        @NotEmpty List<@Valid App> apps) {

    /**
     * One app that uses the shared Postgres server.
     *
     * @param name           short name shown on the card (SMD, SML, SMA)
     * @param description    what the app is, one line
     * @param database       the database it connects to
     * @param maxConnections its connection budget: the progress bar is open connections out of this
     */
    public record App(
            @NotBlank String name,
            @NotBlank String description,
            @NotBlank @Pattern(regexp = "^[a-z_][a-z0-9_]{0,62}$") String database,
            @Min(1) int maxConnections) {
    }
}
