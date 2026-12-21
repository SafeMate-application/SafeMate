/**
 * Module <b>Dashboard</b>: the dashboard page, now with the database health card (connections, latency, capacity).
 * <p>
 * Uses: common. Used by: nobody.
 * <p>
 * Folders: config/ · controller/ · dao/ · dto/ · service/ (layout and rules: CLAUDE.md §4, docs/guide/modular-guide.txt).
 */
@ApplicationModule(displayName = "Dashboard", allowedDependencies = { "common" })
package com.aub.smd.dashboard;

import org.springframework.modulith.ApplicationModule;
