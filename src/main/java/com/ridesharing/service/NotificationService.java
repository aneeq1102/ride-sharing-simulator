package com.ridesharing.service;

import com.ridesharing.event.NotificationEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    /**
     * Listen for notification events and process them
     */
    @KafkaListener(topics = "notifications", groupId = "notification-service-group")
    public void handleNotification(NotificationEvent event) {
        try {
            log.info("📱 NOTIFICATION for User {}: {} - {}",
                    event.getUserId(), event.getTitle(), event.getMessage());

            // In a real application, you would:
            // 1. Send push notifications via FCM/APNs
            // 2. Send SMS via Twilio/AWS SNS
            // 3. Send emails via SendGrid/SES
            // 4. Store notifications in database for user notification center

            processNotification(event);

        } catch (Exception e) {
            log.error("Failed to handle notification", e);
        }
    }

    private void processNotification(NotificationEvent event) {
        // Simulate notification processing
        switch (event.getType()) {
            case TRIP_REQUEST:
                sendDriverNotification(event);
                break;
            case DRIVER_ASSIGNED:
                sendRiderNotification(event);
                break;
            case DRIVER_ARRIVED:
                sendRiderNotification(event);
                break;
            case TRIP_STARTED:
                sendGeneralNotification(event);
                break;
            case TRIP_COMPLETED:
                sendGeneralNotification(event);
                break;
            case TRIP_CANCELLED:
                sendGeneralNotification(event);
                break;
            case DRIVER_NEARBY:
                sendRiderNotification(event);
                break;
            default:
                log.warn("Unknown notification type: {}", event.getType());
        }
    }

    private void sendDriverNotification(NotificationEvent event) {
        // Simulate sending notification to driver
        log.info("🚗 Driver Notification Sent: {}", event.getMessage());
        // In real app: Push notification to driver app, play sound, etc.
    }

    private void sendRiderNotification(NotificationEvent event) {
        // Simulate sending notification to rider
        log.info("🙋 Rider Notification Sent: {}", event.getMessage());
        // In real app: Push notification to rider app, SMS, email, etc.
    }

    private void sendGeneralNotification(NotificationEvent event) {
        // Simulate sending general notification
        log.info("📢 General Notification Sent: {}", event.getMessage());
        // In real app: Push notification, email, etc.
    }
}
