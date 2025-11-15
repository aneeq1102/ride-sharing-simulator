package com.ridesharing.controller;

import com.ridesharing.entity.Rider;
import com.ridesharing.entity.Trip;
import com.ridesharing.service.RiderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/riders")
@RequiredArgsConstructor
@Slf4j
public class RiderController {

    private final RiderService riderService;

    @GetMapping("/{riderId}")
    public ResponseEntity<Rider> getRider(@PathVariable UUID riderId) {
        try {
            Rider rider = riderService.getRiderById(riderId);
            return ResponseEntity.ok(rider);
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/{riderId}/ride")
    public ResponseEntity<Trip> requestRide(
            @PathVariable UUID riderId,
            @RequestBody RideRequestData request) {
        try {
            Trip trip = riderService.requestRide(
                    riderId,
                    request.getPickupLatitude(),
                    request.getPickupLongitude(),
                    request.getDestinationLatitude(),
                    request.getDestinationLongitude(),
                    request.getPickupAddress(),
                    request.getDestinationAddress()
            );
            return ResponseEntity.ok(trip);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(null);
        }
    }

    @PostMapping("/{riderId}/cancel")
    public ResponseEntity<String> cancelRide(
            @PathVariable UUID riderId,
            @RequestBody CancelRequestData request) {
        try {
            riderService.cancelRide(riderId, request.getReason());
            return ResponseEntity.ok("Ride cancelled successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to cancel ride: " + e.getMessage());
        }
    }

    @GetMapping("/{riderId}/trips")
    public ResponseEntity<List<Trip>> getTripHistory(@PathVariable UUID riderId) {
        try {
            List<Trip> trips = riderService.getRiderTripHistory(riderId);
            return ResponseEntity.ok(trips);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(null);
        }
    }

    @GetMapping("/{riderId}/active-trip")
    public ResponseEntity<Trip> getActiveTrip(@PathVariable UUID riderId) {
        try {
            Optional<Trip> activeTrip = riderService.getActiveTrip(riderId);
            if (activeTrip.isPresent()) {
                return ResponseEntity.ok(activeTrip.get());
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(null);
        }
    }

    public static class RideRequestData {
        private Double pickupLatitude;
        private Double pickupLongitude;
        private Double destinationLatitude;
        private Double destinationLongitude;
        private String pickupAddress;
        private String destinationAddress;

        // Getters and setters
        public Double getPickupLatitude() { return pickupLatitude; }
        public void setPickupLatitude(Double pickupLatitude) { this.pickupLatitude = pickupLatitude; }

        public Double getPickupLongitude() { return pickupLongitude; }
        public void setPickupLongitude(Double pickupLongitude) { this.pickupLongitude = pickupLongitude; }

        public Double getDestinationLatitude() { return destinationLatitude; }
        public void setDestinationLatitude(Double destinationLatitude) { this.destinationLatitude = destinationLatitude; }

        public Double getDestinationLongitude() { return destinationLongitude; }
        public void setDestinationLongitude(Double destinationLongitude) { this.destinationLongitude = destinationLongitude; }

        public String getPickupAddress() { return pickupAddress; }
        public void setPickupAddress(String pickupAddress) { this.pickupAddress = pickupAddress; }

        public String getDestinationAddress() { return destinationAddress; }
        public void setDestinationAddress(String destinationAddress) { this.destinationAddress = destinationAddress; }
    }

    public static class CancelRequestData {
        private String reason;

        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }
}
