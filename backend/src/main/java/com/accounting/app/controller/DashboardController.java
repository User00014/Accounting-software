package com.accounting.app.controller;

import com.accounting.app.service.DashboardService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/overview")
    public Map<String, Object> overview(HttpServletRequest request,
                                        @RequestParam(required = false) String period,
                                        @RequestParam(required = false) String month,
                                        @RequestParam(required = false) LocalDate startDate,
                                        @RequestParam(required = false) LocalDate endDate) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return dashboardService.overview(userId, period, month, startDate, endDate);
    }

    @GetMapping("/latest-month")
    public Map<String, Object> latestMonth(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return dashboardService.latestMonth(userId);
    }
}
