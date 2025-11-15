package com.ridesharing.service;

import com.ridesharing.entity.Driver;
import com.ridesharing.entity.Rider;
import com.ridesharing.entity.Trip;
import com.ridesharing.repository.DriverRepository;
import com.ridesharing.repository.RiderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Random;

@Service
@RequiredArgsConstructor
@Slf4j
public class SimulationService {

    private final DriverService driverService;
    private final RiderService riderService;
    private final TripService tripService;
    private final DriverRepository driverRepository;
    private final RiderRepository riderRepository;

    @Value("${app.simulation.auto-start:true}")
    private boolean autoStart;

    @Value("${app.simulation.drivers-count:5}")
    private int driversCount;

    @Value("${app.simulation.riders-count:3}")
    private int ridersCount;

    private final Random random = new Random();
    private volatile boolean simulationRunning = false;

    // Chennai coordinates for simulation
    private static final double CHENNAI_LAT = 13.0827;
    private static final double CHENNAI_LNG = 80.2707;
    private static final double LAT_RANGE = 0.2; // ~22km range
    private static final double LNG_RANGE = 0.2; // ~22km range

    @EventListener(ApplicationReadyEvent.class)
    public void startSimulation() {
        if (autoStart) {
            log.info("Starting ride-sharing simulation...");
            initializeSimulation();
        }
    }

    @Async
    public void initializeSimulation() {
        try {
            // Wait for application to fully start
            Thread.sleep(3000);

            log.info("Initializing simulation with {} drivers and {} riders", driversCount, ridersCount);

            // Start location updates for some drivers
            startDriverLocationUpdates();

            // Start trip simulation
            simulationRunning = true;
            simulateRideRequests();

            log.info("Simulation initialized successfully!");

        } catch (Exception e) {
            log.error("Failed to initialize simulation", e);
        }
    }

    private void startDriverLocationUpdates() {
        List<Driver> drivers = driverRepository.findAll();

        for (Driver driver : drivers.subList(0, Math.min(drivers.size(), driversCount))) {
            // Set driver online
            driverService.setDriverOnline(driver.getId());

            // Start location updates in a separate thread
            startLocationUpdatesForDriver(driver);
        }
    }

    @Async
    public void startLocationUpdatesForDriver(Driver driver) {
        log.info("Starting location updates for driver {}", driver.getName());

        // Random starting location around Chennai
        double currentLat = CHENNAI_LAT + (random.nextDouble() - 0.5) * LAT_RANGE;
        double currentLng = CHENNAI_LNG + (random.nextDouble() - 0.5) * LNG_RANGE;

        try {
            while (simulationRunning) {
                // Simulate movement (small random walk)
                double latChange = (random.nextDouble() - 0.5) * 0.001; // ~111m max change
                double lngChange = (random.nextDouble() - 0.5) * 0.001;

                currentLat = Math.max(CHENNAI_LAT - LAT_RANGE/2,
                        Math.min(CHENNAI_LAT + LAT_RANGE/2, currentLat + latChange));
                currentLng = Math.max(CHENNAI_LNG - LNG_RANGE/2,
                        Math.min(CHENNAI_LNG + LNG_RANGE/2, currentLng + lngChange));

                // Random speed and heading
                double speed = 20 + random.nextDouble() * 40; // 20-60 km/h
                double heading = random.nextDouble() * 360; // 0-360 degrees

                // Publish location update
                driverService.publishLocationUpdate(
                        driver.getId().toString(),
                        currentLat,
                        currentLng,
                        heading,
                        speed
                );

                // Wait before next update
                Thread.sleep(5000 + random.nextInt(3000)); // 5-8 seconds
            }
        } catch (InterruptedException e) {
            log.info("Location updates stopped for driver {}", driver.getName());
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("Error in location updates for driver {}", driver.getName(), e);
        }
    }

    @Async
    public void simulateRideRequests() {
        List<Rider> riders = riderRepository.findAll();

        try {
            while (simulationRunning) {
                // Wait between ride requests
                Thread.sleep(10000 + random.nextInt(20000)); // 10-30 seconds

                if (riders.isEmpty()) {
                    continue;
                }

                // Pick random rider
                Rider rider = riders.get(random.nextInt(riders.size()));

                // Check if rider already has an active trip
                if (riderService.getActiveTrip(rider.getId()).isPresent()) {
                    continue;
                }

                // Generate random pickup and destination within Chennai
                double pickupLat = CHENNAI_LAT + (random.nextDouble() - 0.5) * LAT_RANGE;
                double pickupLng = CHENNAI_LNG + (random.nextDouble() - 0.5) * LNG_RANGE;
                double destLat = CHENNAI_LAT + (random.nextDouble() - 0.5) * LAT_RANGE;
                double destLng = CHENNAI_LNG + (random.nextDouble() - 0.5) * LNG_RANGE;

                // Generate addresses
                String pickupAddress = generateRandomAddress("Pickup");
                String destAddress = generateRandomAddress("Destination");

                try {
                    Trip trip = riderService.requestRide(
                            rider.getId(),
                            pickupLat, pickupLng,
                            destLat, destLng,
                            pickupAddress, destAddress
                    );

                    log.info("🚖 Simulated ride request by {} from {} to {}",
                            rider.getName(), pickupAddress, destAddress);

                    // Schedule trip progression
                    scheduleTripProgression(trip.getId());

                } catch (Exception e) {
                    log.error("Failed to simulate ride request for rider {}", rider.getName(), e);
                }
            }
        } catch (InterruptedException e) {
            log.info("Ride request simulation stopped");
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("Error in ride request simulation", e);
        }
    }

    @Async
    public void scheduleTripProgression(java.util.UUID tripId) {
        try {
            // Wait for driver assignment
            Thread.sleep(5000 + random.nextInt(5000)); // 5-10 seconds

            // Advance trip through stages
            for (int i = 0; i < 3; i++) { // Driver arrives, trip starts, trip completes
                if (!simulationRunning) break;

                tripService.advanceTripState(tripId);

                // Wait between state changes
                Thread.sleep(8000 + random.nextInt(7000)); // 8-15 seconds
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("Failed to progress trip {}", tripId, e);
        }
    }

    private String generateRandomAddress(String type) {
        String[] areas = {
                "T. Nagar", "Anna Nagar", "Velachery", "Adyar", "Mylapore",
                "Nungambakkam", "Besant Nagar", "Sholinganallur", "OMR", "ECR",
                "Tambaram", "Chrompet", "Pallavaram", "Guindy", "Saidapet"
        };

        String[] streets = {
                "Main Road", "Cross Street", "1st Avenue", "2nd Avenue",
                "Gandhi Road", "Nehru Street", "Park Road", "Station Road"
        };

        String area = areas[random.nextInt(areas.length)];
        String street = streets[random.nextInt(streets.length)];
        int number = 1 + random.nextInt(999);

        return number + ", " + street + ", " + area + ", Chennai";
    }

    /**
     * Manually trigger a ride request for testing
     */
    public void triggerRideRequest() {
        List<Rider> riders = riderRepository.findAll();
        if (riders.isEmpty()) {
            log.warn("No riders available for manual ride request");
            return;
        }

        Rider rider = riders.get(random.nextInt(riders.size()));

        // Check if rider already has an active trip
        if (riderService.getActiveTrip(rider.getId()).isPresent()) {
            log.warn("Rider {} already has an active trip", rider.getName());
            return;
        }

        double pickupLat = CHENNAI_LAT + (random.nextDouble() - 0.5) * 0.05;
        double pickupLng = CHENNAI_LNG + (random.nextDouble() - 0.5) * 0.05;
        double destLat = CHENNAI_LAT + (random.nextDouble() - 0.5) * 0.1;
        double destLng = CHENNAI_LNG + (random.nextDouble() - 0.5) * 0.1;

        try {
            Trip trip = riderService.requestRide(
                    rider.getId(),
                    pickupLat, pickupLng,
                    destLat, destLng,
                    generateRandomAddress("Pickup"),
                    generateRandomAddress("Destination")
            );

            log.info("Manual ride request triggered for rider {}", rider.getName());

            // Schedule automatic progression
            scheduleTripProgression(trip.getId());

        } catch (Exception e) {
            log.error("Failed to trigger manual ride request", e);
        }
    }

    /**
     * Stop the simulation
     */
    public void stopSimulation() {
        log.info("Stopping simulation...");
        simulationRunning = false;

        // Set all drivers offline
        List<Driver> drivers = driverRepository.findAll();
        drivers.forEach(driver -> {
            try {
                driverService.setDriverOffline(driver.getId());
            } catch (Exception e) {
                log.error("Failed to set driver {} offline", driver.getId(), e);
            }
        });
    }

    /**
     * Start the simulation
     */
    public void startSimulationManually() {
        if (!simulationRunning) {
            log.info("Starting simulation...");
            initializeSimulation();
        } else {
            log.info("Simulation is already running");
        }
    }

    /**
     * Get simulation status
     */
    public boolean isRunning() {
        return simulationRunning;
    }

    /**
     * Periodic cleanup task
     */
    @Scheduled(fixedRate = 300000) // Every 5 minutes
    public void cleanupTask() {
        if (simulationRunning) {
            log.debug("Simulation running - Active drivers: {}, Total trips: {}",
                    driverService.getOnlineDriverCount(),
                    tripService.getTripStats().getTotalTrips()
            );
        }
    }
}
