package com.ridesharing.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.geo.*;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisGeoService {

    private final RedisTemplate<String, String> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    private static final String DRIVERS_ONLINE_KEY = "drivers:online";
    private static final String DRIVER_STATUS_PREFIX = "driver:status:";
    private static final String DRIVER_LOCATION_PREFIX = "driver:location:";
    private static final String TRIP_PREFIX = "trip:";

    /**
     * Add or update driver location in Redis geospatial index
     */
    public void updateDriverLocation(String driverId, double longitude, double latitude) {
        try {
            Point location = new Point(longitude, latitude);
            redisTemplate.opsForGeo().add(DRIVERS_ONLINE_KEY, location, driverId);

            // Cache driver's current location
            String locationKey = DRIVER_LOCATION_PREFIX + driverId;
            Map<String, String> locationData = Map.of(
                    "latitude", String.valueOf(latitude),
                    "longitude", String.valueOf(longitude),
                    "timestamp", String.valueOf(System.currentTimeMillis())
            );
            redisTemplate.opsForHash().putAll(locationKey, locationData);
            redisTemplate.expire(locationKey, 1, TimeUnit.HOURS);

            log.debug("Updated location for driver {} at {}, {}", driverId, latitude, longitude);
        } catch (Exception e) {
            log.error("Failed to update driver location for driver {}", driverId, e);
        }
    }

    /**
     * Remove driver from geospatial index (when they go offline)
     */
    public void removeDriverLocation(String driverId) {
        try {
            redisTemplate.opsForGeo().remove(DRIVERS_ONLINE_KEY, driverId);
            redisTemplate.delete(DRIVER_LOCATION_PREFIX + driverId);
            log.debug("Removed driver {} from online drivers", driverId);
        } catch (Exception e) {
            log.error("Failed to remove driver location for driver {}", driverId, e);
        }
    }

    /**
     * Find drivers within specified radius of a location
     */
    public List<String> findNearbyDrivers(double longitude, double latitude, double radiusKm, int limit) {
        try {
            Point center = new Point(longitude, latitude);
            Distance radius = new Distance(radiusKm, Metrics.KILOMETERS);
            Circle circle = new Circle(center, radius);

            RedisGeoCommands.GeoRadiusCommandArgs args = RedisGeoCommands.GeoRadiusCommandArgs
                    .newGeoRadiusArgs()
                    .includeDistance()
                    .sortAscending()
                    .limit(limit);

            GeoResults<RedisGeoCommands.GeoLocation<String>> results =
                    redisTemplate.opsForGeo().radius(DRIVERS_ONLINE_KEY, circle, args);

            if (results == null || results.getContent() == null) {
                return List.of();
            }

            List<String> nearbyDrivers = results.getContent()
                    .stream()
                    .map(r -> r.getContent().getName())
                    .collect(Collectors.toList());

            log.debug("Found {} nearby drivers within {}km of {}, {}",
                    nearbyDrivers.size(), radiusKm, latitude, longitude);

            return nearbyDrivers;
        } catch (Exception e) {
            log.error("Failed to find nearby drivers", e);
            return List.of();
        }
    }


    /**
     * Update driver status in Redis cache
     */
    public void updateDriverStatus(String driverId, String status, String currentTripId) {
        try {
            String statusKey = DRIVER_STATUS_PREFIX + driverId;
            Map<String, String> statusData = Map.of(
                    "status", status,
                    "currentTripId", currentTripId != null ? currentTripId : "",
                    "timestamp", String.valueOf(System.currentTimeMillis())
            );
            redisTemplate.opsForHash().putAll(statusKey, statusData);
            redisTemplate.expire(statusKey, 1, TimeUnit.HOURS);

            // If driver goes offline, remove from geo index
            if ("OFFLINE".equals(status)) {
                removeDriverLocation(driverId);
            }

            log.debug("Updated status for driver {} to {}", driverId, status);
        } catch (Exception e) {
            log.error("Failed to update driver status for driver {}", driverId, e);
        }
    }

    /**
     * Get driver status from Redis cache
     */
    public Map<String, Object> getDriverStatus(String driverId) {
        try {
            String statusKey = DRIVER_STATUS_PREFIX + driverId;

            // Raw Redis response (Object → Object)
            Map<Object, Object> raw = stringRedisTemplate
                    .opsForHash()
                    .entries(statusKey);

            // ⬇️ Convert to Map<String, Object> so method return type matches
            Map<String, Object> result = new HashMap<>();

            for (var entry : raw.entrySet()) {
                result.put(entry.getKey().toString(), entry.getValue());
            }

            return result;

        } catch (Exception e) {
            log.error("Failed to get driver status for driver {}", driverId, e);
            return Map.of();  // empty Map<String,Object>
        }
    }


    /**
     * Cache trip information
     */
    public void cacheTrip(String tripId, Map<String, String> tripData) {
        try {
            String tripKey = TRIP_PREFIX + tripId;
            redisTemplate.opsForHash().putAll(tripKey, tripData);
            redisTemplate.expire(tripKey, 2, TimeUnit.HOURS);
            log.debug("Cached trip {}", tripId);
        } catch (Exception e) {
            log.error("Failed to cache trip {}", tripId, e);
        }
    }

    /**
     * Get cached trip information
     */
    public Map<String, String> getCachedTrip(String tripId) {
        try {
            String tripKey = TRIP_PREFIX + tripId;

            Map<Object, Object> raw = redisTemplate.opsForHash().entries(tripKey);

            Map<String, String> result = new HashMap<>();

            for (var entry : raw.entrySet()) {
                String key = entry.getKey().toString();
                String value = entry.getValue() != null ? entry.getValue().toString() : null;
                result.put(key, value);
            }

            return result;

        } catch (Exception e) {
            log.error("Failed to get cached trip {}", tripId, e);
            return Map.of();
        }
    }


    /**
     * Get count of online drivers
     */
    public long getOnlineDriverCount() {
        try {
            return redisTemplate.opsForZSet().size(DRIVERS_ONLINE_KEY);
        } catch (Exception e) {
            log.error("Failed to get online driver count", e);
            return 0;
        }
    }
}
