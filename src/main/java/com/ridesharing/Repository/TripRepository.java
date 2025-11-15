package com.ridesharing.repository;

import com.ridesharing.entity.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TripRepository extends JpaRepository<Trip, UUID> {

    List<Trip> findByRiderId(UUID riderId);

    List<Trip> findByDriverId(UUID driverId);

    List<Trip> findByStatus(Trip.TripStatus status);

    @Query("SELECT t FROM Trip t WHERE t.rider.id = :riderId AND t.status IN ('REQUESTED', 'DRIVER_ASSIGNED', 'DRIVER_ARRIVED', 'IN_PROGRESS')")
    Optional<Trip> findActiveRiderTrip(@Param("riderId") UUID riderId);

    @Query("SELECT t FROM Trip t WHERE t.driver.id = :driverId AND t.status IN ('DRIVER_ASSIGNED', 'DRIVER_ARRIVED', 'IN_PROGRESS')")
    Optional<Trip> findActiveDriverTrip(@Param("driverId") UUID driverId);

    @Query("SELECT COUNT(t) FROM Trip t WHERE t.status IN ('REQUESTED', 'DRIVER_ASSIGNED', 'DRIVER_ARRIVED', 'IN_PROGRESS')")
    long countActiveTrips();
}
