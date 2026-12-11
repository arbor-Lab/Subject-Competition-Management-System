package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.stats.PredictionResponse;
import com.example.subject_competition_management_system.dto.stats.StatsChartResponse;
import com.example.subject_competition_management_system.dto.stats.StatsOverviewResponse;
import com.example.subject_competition_management_system.service.StatisticsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/statistics")
@PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN')")
public class StatisticsController {

    @Autowired
    private StatisticsService statisticsService;

    @GetMapping("/overview")
    public ResponseEntity<StatsOverviewResponse> getOverview() {
        return ResponseEntity.ok(statisticsService.getOverview());
    }

    @GetMapping("/charts")
    public ResponseEntity<StatsChartResponse> getCharts() {
        return ResponseEntity.ok(statisticsService.getCharts());
    }

    @GetMapping({"/insights", "/prediction"})
    public ResponseEntity<PredictionResponse> getPrediction() {
        return ResponseEntity.ok(statisticsService.getPrediction());
    }
}
