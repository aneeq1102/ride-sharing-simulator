package com.ridesharing.service;

import com.ridesharing.entity.Driver;
import com.ridesharing.entity.DriverLocation;
import com.ridesharing.event.DriverLocationEvent;
import com.ridesharing.event.DriverStatusEvent;
import com.ridesharing.event.TripEvent;
import com.ridesharing.repository.DriverLocationRepository;
import com.ridesharing.repository.DriverRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class DriverService {

    private final DriverRepository driverRepository;
    private final DriverLocationRepository driverLocationRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final RedisGeoService redisGeoService;

    private static final String DRIVER_LOCATION_TOPIC = "driver_location";
    private static final String DRIVER_STATUS_TOPIC = "driver_status";

    /**
     * Publish driver location update
     */
    public void publishLocationUpdate(String driverId, double latitude, double longitude, Double heading, Double speed) {
        DriverLocationEvent event = new DriverLocationEvent(driverId, latitude, longitude, heading, speed, LocalDateTime.now());

        try {
            kafkaTemplate.send(DRIVER_LOCATION_TOPIC, driverId, event);
            log.debug("Published location update for driver {}", driverId);
        } catch (Exception e) {
            log.error("Failed to publish location update for driver {}", driverId, e);
        }
    }

    /**
     * Publish driver status change
     */
    public void publishStatusChange(String driverId, DriverStatusEvent.DriverStatus status, String currentTripId) {
        DriverStatusEvent event = new DriverStatusEvent(driverId, status, currentTripId, LocalDateTime.now());

        try {
            kafkaTemplate.send(DRIVER_STATUS_TOPIC, driverId, event);
            log.info("Published status change for driver {} to {}", driverId, status);
        } catch (Exception e) {
            log.error("Failed to publish status change for driver {}", driverId, e);
        }
    }

    /**
     * Update driver status in database
     */
    @Transactional
    public void updateDriverStatus(UUID driverId, Driver.DriverStatus status) {
        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() -> new RuntimeException("Driver not found: " + driverId));

        driver.setStatus(status);
        driverRepository.save(driver);

        // Convert to event enum
        DriverStatusEvent.DriverStatus eventStatus = DriverStatusEvent.DriverStatus.valueOf(status.name());
        publishStatusChange(driverId.toString(), eventStatus, null);

        log.info("Updated driver {} status to {}", driverId, status);
    }

    /**
     * Set driver online
     */
    public void setDriverOnline(UUID driverId) {
        updateDriverStatus(driverId, Driver.DriverStatus.ONLINE);
    }

    /**
     * Set driver offline
     */
    public void setDriverOffline(UUID driverId) {
        updateDriverStatus(driverId, Driver.DriverStatus.OFFLINE);
    }

    /**
     * Set driver busy (assigned to a trip)
     */
    public void setDriverBusy(UUID driverId, String tripId) {
        updateDriverStatus(driverId, Driver.DriverStatus.BUSY);

        // Update Redis with trip info
        redisGeoService.updateDriverStatus(driverId.toString(), "BUSY", tripId);
    }

    /**
     * Get all available drivers
     */
    public List<Driver> getAvailableDrivers() {
        return driverRepository.findByStatus(Driver.DriverStatus.ONLINE);
    }

    /**
     * Store location update in database
     */
    @Transactional
    public void storeLocationUpdate(DriverLocationEvent event) {
        DriverLocation location = new DriverLocation(
                UUID.fromString(event.getDriverId()),
                BigDecimal.valueOf(event.getLatitude()),
                BigDecimal.valueOf(event.getLongitude()),
                event.getTimestamp()
        );

        if (event.getHeading() != null) {
            location.setHeading(BigDecimal.valueOf(event.getHeading()));
        }
        if (event.getSpeed() != null) {
            location.setSpeed(BigDecimal.valueOf(event.getSpeed()));
        }

        driverLocationRepository.save(location);
        log.debug("Stored location update for driver {}", event.getDriverId());
    }

    /**
     * Listen for trip events to update driver status
     */
    @KafkaListener(topics = "trip_events", groupId = "driver-service-group")
    public void handleTripEvent(TripEvent event) {
        try {
            if (event.getDriverId() == null) {
                return; // No driver assigned yet
            }

            UUID driverId = UUID.fromString(event.getDriverId());

            switch (event.getEventType()) {
                case DRIVER_ASSIGNED:
                    setDriverBusy(driverId, event.getTripId());
                    break;
                case TRIP_COMPLETED:
                case TRIP_CANCELLED:
                    updateDriverStatus(driverId, Driver.DriverStatus.ONLINE);
                    break;
                default:
                    // No status change needed for other events
                    break;
            }
        } catch (Exception e) {
            log.error("Failed to handle trip event", e);
        }
    }

    /**
     * Get driver by ID
     */
    public Driver getDriverById(UUID driverId) {
        return driverRepository.findById(driverId)
                .orElseThrow(() -> new RuntimeException("Driver not found: " + driverId));
    }

    /**
     * Get online driver count
     */
    public long getOnlineDriverCount() {
        return driverRepository.countOnlineDrivers();
    }
}
