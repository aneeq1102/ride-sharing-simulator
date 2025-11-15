package com.ridesharing.event;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MatchRequestEvent {
    private String requestId;
    private String riderId;
    private Double pickupLatitude;
    private Double pickupLongitude;
    private Double destinationLatitude;
    private Double destinationLongitude;
    private String pickupAddress;
    private String destinationAddress;
    private String rideType; // ECONOMY, PREMIUM, etc.

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;

    public MatchRequestEvent(String requestId, String riderId, Double pickupLatitude,
                             Double pickupLongitude, Double destinationLatitude,
                             Double destinationLongitude) {
        this.requestId = requestId;
        this.riderId = riderId;
        this.pickupLatitude = pickupLatitude;
        this.pickupLongitude = pickupLongitude;
        this.destinationLatitude = destinationLatitude;
        this.destinationLongitude = destinationLongitude;
        this.rideType = "ECONOMY";
        this.timestamp = LocalDateTime.now();
    }
}
