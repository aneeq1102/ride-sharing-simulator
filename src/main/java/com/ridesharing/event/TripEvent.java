package com.ridesharing.event;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TripEvent {
    public enum TripEventType {
        TRIP_REQUESTED,
        DRIVER_ASSIGNED,
        DRIVER_ARRIVED,
        TRIP_STARTED,
        TRIP_COMPLETED,
        TRIP_CANCELLED
    }

    private String tripId;
    private String riderId;
    private String driverId;
    private TripEventType eventType;
    private Double pickupLatitude;
    private Double pickupLongitude;
    private Double destinationLatitude;
    private Double destinationLongitude;
    private String pickupAddress;
    private String destinationAddress;
    private BigDecimal estimatedFare;
    private BigDecimal actualFare;
    private String cancellationReason;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;

    public TripEvent(String tripId, String riderId, TripEventType eventType) {
        this.tripId = tripId;
        this.riderId = riderId;
        this.eventType = eventType;
        this.timestamp = LocalDateTime.now();
    }

    public TripEvent(String tripId, String riderId, String driverId, TripEventType eventType) {
        this.tripId = tripId;
        this.riderId = riderId;
        this.driverId = driverId;
        this.eventType = eventType;
        this.timestamp = LocalDateTime.now();
    }
}
