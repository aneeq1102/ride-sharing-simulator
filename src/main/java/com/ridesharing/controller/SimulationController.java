package com.ridesharing.controller;

import com.ridesharing.service.DriverService;
import com.ridesharing.service.MatchingService;
import com.ridesharing.service.SimulationService;
import com.ridesharing.service.TripService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/simulation")
@RequiredArgsConstructor
@Slf4j
public class SimulationController {

    private final SimulationService simulationService;
    private final DriverService driverService;
    private final TripService tripService;
    private final MatchingService matchingService;

    @PostMapping("/start")
    public ResponseEntity<String> startSimulation() {
        try {
            simulationService.startSimulationManually();
            return ResponseEntity.ok("Simulation started successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to start simulation: " + e.getMessage());
        }
    }

    @PostMapping("/stop")
    public ResponseEntity<String> stopSimulation() {
        try {
            simulationService.stopSimulation();
            return ResponseEntity.ok("Simulation stopped successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to stop simulation: " + e.getMessage());
        }
    }

    @PostMapping("/trigger-ride")
    public ResponseEntity<String> triggerRideRequest() {
        try {
            simulationService.triggerRideRequest();
            return ResponseEntity.ok("Ride request triggered successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to trigger ride request: " + e.getMessage());
        }
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getSimulationStatus() {
        Map<String, Object> status = new HashMap<>();

        try {
            status.put("running", simulationService.isRunning());
            status.put("onlineDrivers", driverService.getOnlineDriverCount());
            status.put("tripStats", tripService.getTripStats());
            status.put("matchingStats", matchingService.getMatchingStats());

            return ResponseEntity.ok(status);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getDetailedStats() {
        Map<String, Object> stats = new HashMap<>();

        try {
            stats.put("simulation", Map.of(
                    "running", simulationService.isRunning()
            ));

            stats.put("drivers", Map.of(
                    "onlineCount", driverService.getOnlineDriverCount()
            ));

            TripService.TripStats tripStats = tripService.getTripStats();
            stats.put("trips", Map.of(
                    "active", tripStats.getActiveTrips(),
                    "total", tripStats.getTotalTrips()
            ));

            MatchingService.MatchingStats matchingStats = matchingService.getMatchingStats();
            stats.put("matching", Map.of(
                    "onlineDrivers", matchingStats.getOnlineDrivers(),
                    "searchRadiusKm", matchingStats.getSearchRadiusKm(),
                    "maxDriversToConsider", matchingStats.getMaxDriversToConsider()
            ));

            return ResponseEntity.ok(stats);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
