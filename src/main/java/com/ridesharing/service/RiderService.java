package com.ridesharing.service;

import com.ridesharing.entity.Rider;
import com.ridesharing.entity.Trip;
import com.ridesharing.event.MatchRequestEvent;
import com.ridesharing.event.NotificationEvent;
import com.ridesharing.event.TripEvent;
import com.ridesharing.repository.RiderRepository;
import com.ridesharing.repository.TripRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class RiderService {

    private final RiderRepository riderRepository;
    private final TripRepository tripRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String MATCH_REQUEST_TOPIC = "match_requests";
    private static final String TRIP_EVENTS_TOPIC = "trip_events";

    /**
     * Request a ride
     */
    @Transactional
    public Trip requestRide(UUID riderId, double pickupLat, double pickupLng,
                            double destLat, double destLng, String pickupAddress, String destAddress) {

        // Check if rider has an active trip
        Optional<Trip> activeTrip = tripRepository.findActiveRiderTrip(riderId);
        if (activeTrip.isPresent()) {
            throw new RuntimeException("Rider already has an active trip");
        }

        Rider rider = riderRepository.findById(riderId)
                .orElseThrow(() -> new RuntimeException("Rider not found: " + riderId));

        // Create new trip
        Trip trip = new Trip();
        trip.setRider(rider);
        trip.setStatus(Trip.TripStatus.REQUESTED);
        trip.setPickupLatitude(BigDecimal.valueOf(pickupLat));
        trip.setPickupLongitude(BigDecimal.valueOf(pickupLng));
        trip.setDestinationLatitude(BigDecimal.valueOf(destLat));
        trip.setDestinationLongitude(BigDecimal.valueOf(destLng));
        trip.setPickupAddress(pickupAddress);
        trip.setDestinationAddress(destAddress);
        trip.setRequestedAt(LocalDateTime.now());

        // Calculate estimated fare (simple formula for demo)
        double distance = calculateDistance(pickupLat, pickupLng, destLat, destLng);
        BigDecimal estimatedFare = BigDecimal.valueOf(5.0 + (distance * 2.0)); // Base fare + per km
        trip.setEstimatedFare(estimatedFare);
        trip.setDistanceKm(BigDecimal.valueOf(distance));

        trip = tripRepository.save(trip);

        // Publish trip requested event
        TripEvent tripEvent = new TripEvent(
                trip.getId().toString(),
                riderId.toString(),
                TripEvent.TripEventType.TRIP_REQUESTED
        );
        tripEvent.setPickupLatitude(pickupLat);
        tripEvent.setPickupLongitude(pickupLng);
        tripEvent.setDestinationLatitude(destLat);
        tripEvent.setDestinationLongitude(destLng);
        tripEvent.setPickupAddress(pickupAddress);
        tripEvent.setDestinationAddress(destAddress);
        tripEvent.setEstimatedFare(estimatedFare);

        kafkaTemplate.send(TRIP_EVENTS_TOPIC, trip.getId().toString(), tripEvent);

        // Publish match request
        MatchRequestEvent matchRequest = new MatchRequestEvent(
                UUID.randomUUID().toString(),
                riderId.toString(),
                pickupLat, pickupLng, destLat, destLng
        );
        matchRequest.setPickupAddress(pickupAddress);
        matchRequest.setDestinationAddress(destAddress);

        kafkaTemplate.send(MATCH_REQUEST_TOPIC, riderId.toString(), matchRequest);

        log.info("Rider {} requested a ride from {}, {} to {}, {}",
                riderId, pickupLat, pickupLng, destLat, destLng);

        return trip;
    }

    /**
     * Cancel a ride
     */
    @Transactional
    public void cancelRide(UUID riderId, String reason) {
        Optional<Trip> activeTrip = tripRepository.findActiveRiderTrip(riderId);
        if (activeTrip.isEmpty()) {
            throw new RuntimeException("No active trip found for rider");
        }

        Trip trip = activeTrip.get();
        trip.setStatus(Trip.TripStatus.CANCELLED);
        trip.setCancelledAt(LocalDateTime.now());
        trip.setCancellationReason(reason);
        tripRepository.save(trip);

        // Publish trip cancelled event
        TripEvent tripEvent = new TripEvent(
                trip.getId().toString(),
                riderId.toString(),
                trip.getDriver() != null ? trip.getDriver().getId().toString() : null,
                TripEvent.TripEventType.TRIP_CANCELLED
        );
        tripEvent.setCancellationReason(reason);

        kafkaTemplate.send(TRIP_EVENTS_TOPIC, trip.getId().toString(), tripEvent);

        log.info("Rider {} cancelled trip {}: {}", riderId, trip.getId(), reason);
    }

    /**
     * Get rider's trip history
     */
    public List<Trip> getRiderTripHistory(UUID riderId) {
        return tripRepository.findByRiderId(riderId);
    }

    /**
     * Get rider's active trip
     */
    public Optional<Trip> getActiveTrip(UUID riderId) {
        return tripRepository.findActiveRiderTrip(riderId);
    }

    /**
     * Listen for trip events
     */
    @KafkaListener(topics = "trip_events", groupId = "rider-service-group")
    public void handleTripEvent(TripEvent event) {
        try {
            log.info("Rider service received trip event: {} for trip {}",
                    event.getEventType(), event.getTripId());

            // Handle specific events that riders care about
            switch (event.getEventType()) {
                case DRIVER_ASSIGNED:
                    // Rider will be notified via notification service
                    break;
                case DRIVER_ARRIVED:
                    // Rider will be notified via notification service
                    break;
                case TRIP_STARTED:
                    // Rider will be notified via notification service
                    break;
                case TRIP_COMPLETED:
                    // Update trip completion logic if needed
                    break;
                default:
                    break;
            }
        } catch (Exception e) {
            log.error("Failed to handle trip event in rider service", e);
        }
    }

    /**
     * Listen for notifications
     */
    @KafkaListener(topics = "notifications", groupId = "rider-notification-group")
    public void handleNotification(NotificationEvent event) {
        try {
            log.info("Rider {} received notification: {}", event.getUserId(), event.getMessage());
            // In a real app, this would send push notifications, SMS, etc.
        } catch (Exception e) {
            log.error("Failed to handle notification", e);
        }
    }

    /**
     * Get rider by ID
     */
    public Rider getRiderById(UUID riderId) {
        return riderRepository.findById(riderId)
                .orElseThrow(() -> new RuntimeException("Rider not found: " + riderId));
    }

    /**
     * Calculate distance between two points (Haversine formula)
     */
    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6371; // Radius of the earth in km

        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);
        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        double distance = R * c; // Distance in km

        return distance;
    }
}
