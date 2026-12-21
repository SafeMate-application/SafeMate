package com.aub.smd.dashboard.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.aub.smd.dashboard.dto.AppConnectionView;
import com.aub.smd.dashboard.dto.CapacitySlice;
import com.aub.smd.dashboard.dto.CapacityView;
import com.aub.smd.dashboard.dto.ConnectionStatus;
import com.aub.smd.dashboard.dto.ConnectivityMap;
import com.aub.smd.dashboard.dto.DbHealthView;
import com.aub.smd.dashboard.dto.LatencyChartView;
import com.aub.smd.dashboard.service.DbHealthService;

/** Tests the dashboard routes ({@code /} redirect, connectivity + performance cards, error state). */
@WebMvcTest(DashboardController.class)
@WithMockUser(username = "admin", roles = "ADMIN")
class DashboardControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    DbHealthService dbHealth;

    @Test
    void rootRedirectsToDashboard() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void dashboardRendersHealthCardWithLayout() throws Exception {
        given(dbHealth.overview()).willReturn(healthy());

        mvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("dashboard/index"))
                .andExpect(content().string(containsString("<title>Dashboard · SafeMate Back Office</title>")))
                .andExpect(content().string(containsString("Connectivity")))
                .andExpect(content().string(containsString("Database performance")))
                .andExpect(content().string(containsString("No connection found")))
                .andExpect(content().string(containsString("1 needs attention")))
                .andExpect(content().string(containsString("6.5 GB")))
                .andExpect(content().string(containsString("M44.0 100.0 L592.0 80.0")))
                .andExpect(content().string(containsString("no link")))
                // sidebar is present and Dashboard is the active item
                .andExpect(content().string(containsString("href=\"/ml/ocr\"")))
                .andExpect(content().string(containsString("aria-current=\"page\">Dashboard</a>")));
    }

    @Test
    void dashboardShowsErrorStateWhenDatabaseIsDown() throws Exception {
        given(dbHealth.overview()).willReturn(DbHealthView.unavailable("10:00:00", emptyChart()));

        mvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Can't reach the database")));
    }

    private static DbHealthView healthy() {
        List<AppConnectionView> apps = List.of(
                new AppConnectionView("SMD", "Back office", "sma", ConnectionStatus.CONNECTED, 10, 3, 10, 30,
                        "Connected", "3 of 10 busy right now, 10 open on database sma."),
                new AppConnectionView("SMA", "API", "smapi", ConnectionStatus.NOT_FOUND, 0, 0, 20, 0,
                        "No connection found", "SMA has no database (smapi) on this server yet."));
        CapacityView capacity = new CapacityView("24.7 MB", "6.5 GB", "6.48 GB", "0.4%", 0.8,
                CapacityView.Level.OK, "Healthy", "Plenty of room.", 70, 90, "4.55 GB", "5.85 GB",
                List.of(new CapacitySlice("sma", "SMD", "8.3 MB", 100, "100%", "#257DE0", false)), false);
        LatencyChartView latency = new LatencyChartView("M44.0 100.0 L592.0 80.0", "M44.0 100.0 Z",
                List.of(new LatencyChartView.LatencyPoint(44, 100, "20 ms", "10:00:00", 44, 274),
                        new LatencyChartView.LatencyPoint(592, 80, "30 ms", "10:00:20", 318, 274)),
                "30 ms", "25 ms", "30 ms", "50 ms", "25 ms", "10:00:00", "Every 20 s, last 30 checks");
        ConnectivityMap map = new ConnectivityMap(128, 12, List.of(
                new ConnectivityMap.Link(apps.get(0), 0, "M190 27 C288 27 288 56 386 56", 288, 41),
                new ConnectivityMap.Link(apps.get(1), 70, "M190 97 C288 97 288 72 386 72", 288, 85)));
        return new DbHealthView(true, "10:00:20", "30 ms", 1, 1, apps, map, capacity, latency, 4, 100);
    }

    private static LatencyChartView emptyChart() {
        return new LatencyChartView("", "", List.of(), "–", "–", "–", "", "", "", "Every 20 s, last 30 checks");
    }
}
