package com.aub.smd.dashboard.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.aub.smd.dashboard.service.DbHealthService;

/**
 * Dashboard menu: {@code /} redirects here; the page shows the database health card.
 * <p>
 * Rules: no polling endpoint on purpose; the page refreshes only when the user asks (see DbHealthSampler).
 */
@Controller
class DashboardController {

    private final DbHealthService dbHealth;

    DashboardController(DbHealthService dbHealth) {
        this.dbHealth = dbHealth;
    }

    @GetMapping("/")
    String root() {
        return "redirect:/dashboard";
    }

    @GetMapping("/dashboard")
    String index(Model model) {
        model.addAttribute("db", dbHealth.overview());
        return "dashboard/index";
    }
}
