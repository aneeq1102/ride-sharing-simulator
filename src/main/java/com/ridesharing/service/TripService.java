package com.ridesharing.service;

import com.ridesharing.entity.Driver;
import com.ridesharing.entity.Trip;
import com.ridesharing.event.NotificationEvent;
import com.ridesharing.event.TripEvent;
import com.ridesharing.repository.DriverRepository;
import com.ridesharing.repository.TripRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TripService {

    private final TripRepository tripRepository;
    private final DriverRepository driverRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final RedisGeoService redisGeoService;

    private static final String TRIP_EVENTS_TOPIC = "trip_events";
    private static final String NOTIFICATIONS_TOPIC = "notifications";

    /**
     * Listen for trip events and manage trip lifecycle
     */
    @KafkaListener(topics = "trip_events", groupId = "trip-service-group")
    @Transactional
    public void handleTripEvent(TripEvent event) {
        try {
            UUID tripId = UUID.fromString(event.getTripId());
            Trip trip = tripRepository.findById(tripId).orElse(null);

            if (trip == null && event.getEventType() != TripEvent.TripEventType.TRIP_REQUESTED) {
                log.warn("Trip not found for event: {}", event.getTripId());
                return;
            }

            switch (event.getEventType()) {
                case TRIP_REQUESTED:
                    // Trip should already be created by RiderService
                    log.info("Trip {} requested by rider {}", event.getTripId(), event.getRiderId());
                    break;

                case DRIVER_ASSIGNED:
                    handleDriverAssignment(trip, event);
                    break;

                case DRIVER_ARRIVED:
                    handleDriverArrival(trip, event);
                    break;

                case TRIP_STARTED:
                    handleTripStart(trip, event);
                    break;

                case TRIP_COMPLETED:
                    handleTripCompletion(trip, event);
                    break;

                case TRIP_CANCELLED:
                    handleTripCancellation(trip, event);
                    break;

                default:
                    log.warn("Unknown trip event type: {}", event.getEventType());
            }

        } catch (Exception e) {
            log.error("Failed to handle trip event: {}", event.getEventType(), e);
        }
    }

    private void handleDriverAssignment(Trip trip, TripEvent event) {
        if (trip == null) {
            log.error("Trip not found for driver assignment: {}", event.getTripId());
            return;
        }

        UUID driverId = UUID.fromString(event.getDriverId());
        Driver driver = driverRepository.findById(driverId).orElse(null);

        if (driver == null) {
            log.error("Driver not found: {}", driverId);
            return;
        }

        trip.setDriver(driver);
        trip.setStatus(Trip.TripStatus.DRIVER_ASSIGNED);
        trip.setAcceptedAt(LocalDateTime.now());
        tripRepository.save(trip);

        // Cache trip info in Redis
        Map<String, String> tripData = new HashMap<>();
        tripData.put("riderId", trip.getRider().getId().toString());
        tripData.put("driverId", driver.getId().toString());
        tripData.put("status", "DRIVER_ASSIGNED");
        tripData.put("pickupLat", trip.getPickupLatitude().toString());
        tripData.put("pickupLng", trip.getPickupLongitude().toString());
        redisGeoService.cacheTrip(event.getTripId(), tripData);

        // Send notifications
        sendNotification(trip.getRider().getId().toString(), NotificationEvent.NotificationType.DRIVER_ASSIGNED,
                "Driver Assigned", "Driver " + driver.getName() + " has been assigned to your trip", event.getTripId());

        log.info("Driver {} assigned to trip {}", driverId, event.getTripId());
    }

    private void handleDriverArrival(Trip trip, TripEvent event) {
        trip.setStatus(Trip.TripStatus.DRIVER_ARRIVED);
        tripRepository.save(trip);

        sendNotification(trip.getRider().getId().toString(), NotificationEvent.NotificationType.DRIVER_ARRIVED,
                "Driver Arrived", "Your driver has arrived at the pickup location", event.getTripId());

        log.info("Driver arrived for trip {}", event.getTripId());
    }

    private void handleTripStart(Trip trip, TripEvent event) {
        trip.setStatus(Trip.TripStatus.IN_PROGRESS);
        trip.setStartedAt(LocalDateTime.now());
        tripRepository.save(trip);

        sendNotification(trip.getRider().getId().toString(), NotificationEvent.NotificationType.TRIP_STARTED,
                "Trip Started", "Your trip has started", event.getTripId());

        log.info("Trip {} started", event.getTripId());
    }

    private void handleTripCompletion(Trip trip, TripEvent event) {
        trip.setStatus(Trip.TripStatus.COMPLETED);
        trip.setCompletedAt(LocalDateTime.now());

        if (event.getActualFare() != null) {
            trip.setActualFare(event.getActualFare());
        }

        tripRepository.save(trip);

        // Update driver and rider trip counts
        updateTripCounts(trip);

        sendNotification(trip.getRider().getId().toString(), NotificationEvent.NotificationType.TRIP_COMPLETED,
                "Trip Completed", "Your trip has been completed. Thank you for riding with us!", event.getTripId());

        if (trip.getDriver() != null) {
            sendNotification(trip.getDriver().getId().toString(), NotificationEvent.NotificationType.TRIP_COMPLETED,
                    "Trip Completed", "Trip completed successfully", event.getTripId());
        }

        log.info("Trip {} completed", event.getTripId());
    }

    private void handleTripCancellation(Trip trip, TripEvent event) {
        trip.setStatus(Trip.TripStatus.CANCELLED);
        trip.setCancelledAt(LocalDateTime.now());
        if (event.getCancellationReason() != null) {
            trip.setCancellationReason(event.getCancellationReason());
        }
        tripRepository.save(trip);

        sendNotification(trip.getRider().getId().toString(), NotificationEvent.NotificationType.TRIP_CANCELLED,
                "Trip Cancelled", "Your trip has been cancelled", event.getTripId());

        if (trip.getDriver() != null) {
            sendNotification(trip.getDriver().getId().toString(), NotificationEvent.NotificationType.TRIP_CANCELLED,
                    "Trip Cancelled", "Trip has been cancelled", event.getTripId());
        }

        log.info("Trip {} cancelled: {}", event.getTripId(), event.getCancellationReason());
    }

    private void updateTripCounts(Trip trip) {
        // Update rider trip count
        trip.getRider().setTotalTrips(trip.getRider().getTotalTrips() + 1);

        // Update driver trip count
        if (trip.getDriver() != null) {
            trip.getDriver().setTotalTrips(trip.getDriver().getTotalTrips() + 1);
            driverRepository.save(trip.getDriver());
        }
    }

    private void sendNotification(String userId, NotificationEvent.NotificationType type,
                                  String title, String message, String tripId) {
        try {
            NotificationEvent notification = new NotificationEvent(userId, type, title, message, tripId);
            kafkaTemplate.send(NOTIFICATIONS_TOPIC, userId, notification);
            log.debug("Sent notification to user {}: {}", userId, message);
        } catch (Exception e) {
            log.error("Failed to send notification to user {}", userId, e);
        }
    }

    /**
     * Manually advance trip to next state (for simulation)
     */
    @Transactional
    public void advanceTripState(UUID tripId) {
        Trip trip = tripRepository.findById(tripId).orElse(null);
        if (trip == null) {
            log.warn("Trip not found: {}", tripId);
            return;
        }

        TripEvent.TripEventType nextEventType = null;

        switch (trip.getStatus()) {
            case DRIVER_ASSIGNED:
                nextEventType = TripEvent.TripEventType.DRIVER_ARRIVED;
                break;
            case DRIVER_ARRIVED:
                nextEventType = TripEvent.TripEventType.TRIP_STARTED;
                break;
            case IN_PROGRESS:
                nextEventType = TripEvent.TripEventType.TRIP_COMPLETED;
                break;
            default:
                log.warn("Cannot advance trip in status: {}", trip.getStatus());
                return;
        }

        TripEvent event = new TripEvent(
                tripId.toString(),
                trip.getRider().getId().toString(),
                trip.getDriver() != null ? trip.getDriver().getId().toString() : null,
                nextEventType
        );

        if (nextEventType == TripEvent.TripEventType.TRIP_COMPLETED) {
            // Calculate final fare (simple calculation for demo)
            BigDecimal finalFare = trip.getEstimatedFare().multiply(BigDecimal.valueOf(1.1)); // Add 10% for demo
            event.setActualFare(finalFare);
        }

        kafkaTemplate.send(TRIP_EVENTS_TOPIC, tripId.toString(), event);
        log.info("Advanced trip {} to state {}", tripId, nextEventType);
    }

    /**
     * Get trip statistics
     */
    public TripStats getTripStats() {
        long activeTrips = tripRepository.countActiveTrips();
        long totalTrips = tripRepository.count();

        return new TripStats(activeTrips, totalTrips);
    }

    /**
     * Trip statistics data class
     */
    public static class TripStats {
        private final long activeTrips;
        private final long totalTrips;

        public TripStats(long activeTrips, long totalTrips) {
            this.activeTrips = activeTrips;
            this.totalTrips = totalTrips;
        }

        public long getActiveTrips() { return activeTrips; }
        public long getTotalTrips() { return totalTrips; }

        @Override
        public String toString() {
            return String.format("TripStats{activeTrips=%d, totalTrips=%d}", activeTrips, totalTrips);
        }
    }
}
