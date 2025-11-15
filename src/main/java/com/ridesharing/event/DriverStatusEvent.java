package com.ridesharing.event;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DriverStatusEvent {
    public enum DriverStatus {
        ONLINE,
        OFFLINE,
        BUSY
    }

    private String driverId;
    private DriverStatus status;
    private String currentTripId;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;

    public DriverStatusEvent(String driverId, DriverStatus status) {
        this.driverId = driverId;
        this.status = status;
        this.timestamp = LocalDateTime.now();
    }
}
