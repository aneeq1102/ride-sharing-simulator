package com.ridesharing.service;

import com.ridesharing.entity.Driver;
import com.ridesharing.event.DriverLocationEvent;
import com.ridesharing.event.MatchRequestEvent;
import com.ridesharing.event.TripEvent;
import com.ridesharing.repository.DriverRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class MatchingService {

    private final RedisGeoService redisGeoService;
    private final DriverRepository driverRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.matching.search-radius-km:5}")
    private double searchRadiusKm;

    @Value("${app.matching.max-drivers-to-consider:10}")
    private int maxDriversToConsider;

    private static final String TRIP_EVENTS_TOPIC = "trip_events";

    /**
     * Listen for driver location updates and update Redis geo index
     */
    @KafkaListener(topics = "driver_location", groupId = "matching-service-group")
    public void handleDriverLocationUpdate(DriverLocationEvent event) {
        try {
            // Update Redis geo index
            redisGeoService.updateDriverLocation(
                    event.getDriverId(),
                    event.getLongitude(),
                    event.getLatitude()
            );

            log.debug("Updated geo index for driver {} at location {}, {}",
                    event.getDriverId(), event.getLatitude(), event.getLongitude());

        } catch (Exception e) {
            log.error("Failed to handle driver location update", e);
        }
    }

    /**
     * Listen for match requests and find suitable drivers
     */
    @KafkaListener(topics = "match_requests", groupId = "matching-service-group")
    public void handleMatchRequest(MatchRequestEvent event) {
        try {
            log.info("Processing match request for rider {} at {}, {}",
                    event.getRiderId(), event.getPickupLatitude(), event.getPickupLongitude());

            // Find nearby drivers using Redis geo queries
            List<String> nearbyDriverIds = redisGeoService.findNearbyDrivers(
                    event.getPickupLongitude(),
                    event.getPickupLatitude(),
                    searchRadiusKm,
                    maxDriversToConsider
            );

            if (nearbyDriverIds.isEmpty()) {
                log.warn("No drivers found near rider {} pickup location", event.getRiderId());
                return;
            }

            // Find the best available driver
            Optional<String> bestDriverId = selectBestDriver(nearbyDriverIds);

            if (bestDriverId.isPresent()) {
                // Assign driver to the trip
                assignDriverToTrip(event, bestDriverId.get());
            } else {
                log.warn("No available drivers found for rider {} after filtering", event.getRiderId());
            }

        } catch (Exception e) {
            log.error("Failed to handle match request", e);
        }
    }

    /**
     * Select the best driver from nearby drivers based on various criteria
     */
    private Optional<String> selectBestDriver(List<String> nearbyDriverIds) {
        for (String driverId : nearbyDriverIds) {
            try {
                UUID driverUUID = UUID.fromString(driverId);
                Driver driver = driverRepository.findById(driverUUID).orElse(null);

                if (driver != null && driver.getStatus() == Driver.DriverStatus.ONLINE) {

                    // Redis returns Map<String, Object>
                    var driverStatus = redisGeoService.getDriverStatus(driverId);

                    // Safe conversion from Object → String
                    Object statusObj = driverStatus.get("status");
                    String status = statusObj != null ? statusObj.toString() : null;

                    if ("ONLINE".equals(status) || status == null) {
                        log.info("Selected driver {} for matching", driverId);
                        return Optional.of(driverId);
                    }
                }
            } catch (Exception e) {
                log.error("Error checking driver {} availability", driverId, e);
            }
        }

        return Optional.empty();
    }


    /**
     * Assign the selected driver to the trip
     */
    private void assignDriverToTrip(MatchRequestEvent matchRequest, String driverId) {
        try {
            // Create trip assignment event
            TripEvent tripEvent = new TripEvent(
                    matchRequest.getRequestId(),
                    matchRequest.getRiderId(),
                    driverId,
                    TripEvent.TripEventType.DRIVER_ASSIGNED
            );

            tripEvent.setPickupLatitude(matchRequest.getPickupLatitude());
            tripEvent.setPickupLongitude(matchRequest.getPickupLongitude());
            tripEvent.setDestinationLatitude(matchRequest.getDestinationLatitude());
            tripEvent.setDestinationLongitude(matchRequest.getDestinationLongitude());
            tripEvent.setPickupAddress(matchRequest.getPickupAddress());
            tripEvent.setDestinationAddress(matchRequest.getDestinationAddress());

            // Publish driver assignment event
            kafkaTemplate.send(TRIP_EVENTS_TOPIC, matchRequest.getRequestId(), tripEvent);

            // Update driver status to busy in Redis
            redisGeoService.updateDriverStatus(driverId, "BUSY", matchRequest.getRequestId());

            log.info("Assigned driver {} to trip {} for rider {}",
                    driverId, matchRequest.getRequestId(), matchRequest.getRiderId());

        } catch (Exception e) {
            log.error("Failed to assign driver to trip", e);
        }
    }

    /**
     * Handle driver status changes
     */
    @KafkaListener(topics = "driver_status", groupId = "matching-service-group")
    public void handleDriverStatusChange(com.ridesharing.event.DriverStatusEvent event) {
        try {
            String status = event.getStatus().toString();
            redisGeoService.updateDriverStatus(event.getDriverId(), status, event.getCurrentTripId());

            log.debug("Updated driver {} status to {} in Redis", event.getDriverId(), status);
        } catch (Exception e) {
            log.error("Failed to handle driver status change", e);
        }
    }

    /**
     * Get matching statistics
     */
    public MatchingStats getMatchingStats() {
        long onlineDrivers = redisGeoService.getOnlineDriverCount();
        return new MatchingStats(onlineDrivers, searchRadiusKm, maxDriversToConsider);
    }

    /**
     * Matching statistics data class
     */
    public static class MatchingStats {
        private final long onlineDrivers;
        private final double searchRadiusKm;
        private final int maxDriversToConsider;

        public MatchingStats(long onlineDrivers, double searchRadiusKm, int maxDriversToConsider) {
            this.onlineDrivers = onlineDrivers;
            this.searchRadiusKm = searchRadiusKm;
            this.maxDriversToConsider = maxDriversToConsider;
        }

        public long getOnlineDrivers() { return onlineDrivers; }
        public double getSearchRadiusKm() { return searchRadiusKm; }
        public int getMaxDriversToConsider() { return maxDriversToConsider; }

        @Override
        public String toString() {
            return String.format("MatchingStats{onlineDrivers=%d, searchRadiusKm=%.1f, maxDriversToConsider=%d}",
                    onlineDrivers, searchRadiusKm, maxDriversToConsider);
        }
    }
}
