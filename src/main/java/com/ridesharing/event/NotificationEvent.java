package com.ridesharing.event;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationEvent {
    public enum NotificationType {
        TRIP_REQUEST,
        DRIVER_ASSIGNED,
        DRIVER_ARRIVED,
        TRIP_STARTED,
        TRIP_COMPLETED,
        TRIP_CANCELLED,
        DRIVER_NEARBY
    }

    private String userId;
    private NotificationType type;
    private String title;
    private String message;
    private String tripId;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;

    public NotificationEvent(String userId, NotificationType type, String title, String message) {
        this.userId = userId;
        this.type = type;
        this.title = title;
        this.message = message;
        this.timestamp = LocalDateTime.now();
    }

    public NotificationEvent(String userId, NotificationType type, String title, String message, String tripId) {
        this.userId = userId;
        this.type = type;
        this.title = title;
        this.message = message;
        this.tripId = tripId;
        this.timestamp = LocalDateTime.now();
    }
}
