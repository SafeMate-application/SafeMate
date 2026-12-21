package com.aub.smd.dashboard.dao;

import java.time.Clock;
import java.util.List;

import javax.sql.DataSource;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.aub.smd.dashboard.config.DashboardProperties;
import com.aub.smd.dashboard.dto.DatabaseStat;
import com.aub.smd.dashboard.dto.DbStatsSnapshot;

/**
 * Reads server-wide stats from the Postgres catalog: database sizes, open connections, round-trip time.
 * <p>
 * Works for any login role: a size SMD may not read comes back {@code null} instead of failing the query.
 * Connections are counted per database from {@code pg_stat_activity}, which every role may see; whether one is
 * busy is visible only for SMD's own role (or with pg_read_all_stats), so others may count as not busy.
 * <p>
 * Rules: static SQL only; own READ ONLY transaction with {@code smd.dashboard.query-timeout}.
 */
@Component
@EnableConfigurationProperties(DashboardProperties.class)
public class DbStatsDao {

    private static final String DATABASES = """
            SELECT d.datname,
                   CASE WHEN has_database_privilege(d.datname, 'CONNECT')
                          OR pg_has_role('pg_read_all_stats', 'MEMBER')
                        THEN pg_database_size(d.datname) END AS size_bytes,
                   (SELECT count(*) FROM pg_stat_activity a
                     WHERE a.datid = d.oid AND a.backend_type = 'client backend') AS connections,
                   (SELECT count(*) FROM pg_stat_activity a
                     WHERE a.datid = d.oid AND a.backend_type = 'client backend'
                       AND a.state IS NOT NULL AND a.state <> 'idle') AS active
              FROM pg_database d
             WHERE NOT d.datistemplate
             ORDER BY d.datname""";

    private final JdbcTemplate jdbc;
    private final Clock clock;

    DbStatsDao(DataSource dataSource, DashboardProperties properties, Clock clock) {
        this.jdbc = new JdbcTemplate(dataSource);
        this.jdbc.setQueryTimeout((int) Math.max(1, properties.queryTimeout().toSeconds()));
        this.clock = clock;
    }

    /** Runs one probe. Throws Spring's {@code DataAccessException} when Postgres does not answer. */
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public DbStatsSnapshot read() {
        // The transaction already holds a connection, so this times the network + server, not the pool.
        long start = System.nanoTime();
        jdbc.queryForObject("SELECT 1", Integer.class);
        long roundTripMs = (System.nanoTime() - start) / 1_000_000;

        Integer maxConnections = jdbc.queryForObject("SELECT current_setting('max_connections')::int", Integer.class);
        List<DatabaseStat> databases = jdbc.query(DATABASES, (rs, i) -> new DatabaseStat(
                rs.getString(1), (Long) rs.getObject(2), rs.getInt(3), rs.getInt(4)));
        return new DbStatsSnapshot(List.copyOf(databases), maxConnections == null ? 0 : maxConnections,
                roundTripMs, clock.instant());
    }
}
