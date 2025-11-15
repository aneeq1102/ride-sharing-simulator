package com.ridesharing.controller;

import com.ridesharing.entity.Driver;
import com.ridesharing.service.DriverService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/drivers")
@RequiredArgsConstructor
@Slf4j
public class DriverController {

    private final DriverService driverService;

    @GetMapping
    public ResponseEntity<List<Driver>> getAllDrivers() {
        List<Driver> drivers = driverService.getAvailableDrivers();
        return ResponseEntity.ok(drivers);
    }

    @GetMapping("/{driverId}")
    public ResponseEntity<Driver> getDriver(@PathVariable UUID driverId) {
        try {
            Driver driver = driverService.getDriverById(driverId);
            return ResponseEntity.ok(driver);
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/{driverId}/online")
    public ResponseEntity<String> setDriverOnline(@PathVariable UUID driverId) {
        try {
            driverService.setDriverOnline(driverId);
            return ResponseEntity.ok("Driver set online successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to set driver online: " + e.getMessage());
        }
    }

    @PostMapping("/{driverId}/offline")
    public ResponseEntity<String> setDriverOffline(@PathVariable UUID driverId) {
        try {
            driverService.setDriverOffline(driverId);
            return ResponseEntity.ok("Driver set offline successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to set driver offline: " + e.getMessage());
        }
    }

    @PostMapping("/{driverId}/location")
    public ResponseEntity<String> updateLocation(
            @PathVariable UUID driverId,
            @RequestBody LocationUpdateRequest request) {
        try {
            driverService.publishLocationUpdate(
                    driverId.toString(),
                    request.getLatitude(),
                    request.getLongitude(),
                    request.getHeading(),
                    request.getSpeed()
            );
            return ResponseEntity.ok("Location updated successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to update location: " + e.getMessage());
        }
    }

    @GetMapping("/count/online")
    public ResponseEntity<Long> getOnlineDriverCount() {
        long count = driverService.getOnlineDriverCount();
        return ResponseEntity.ok(count);
    }

    public static class LocationUpdateRequest {
        private Double latitude;
        private Double longitude;
        private Double heading;
        private Double speed;

        // Getters and setters
        public Double getLatitude() { return latitude; }
        public void setLatitude(Double latitude) { this.latitude = latitude; }

        public Double getLongitude() { return longitude; }
        public void setLongitude(Double longitude) { this.longitude = longitude; }

        public Double getHeading() { return heading; }
        public void setHeading(Double heading) { this.heading = heading; }

        public Double getSpeed() { return speed; }
        public void setSpeed(Double speed) { this.speed = speed; }
    }
}
