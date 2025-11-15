package com.ridesharing.repository;

import com.ridesharing.entity.DriverLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface DriverLocationRepository extends JpaRepository<DriverLocation, Long> {

    List<DriverLocation> findByDriverIdOrderByTimestampDesc(UUID driverId);

    @Query("SELECT dl FROM DriverLocation dl WHERE dl.driverId = :driverId AND dl.timestamp >= :since ORDER BY dl.timestamp DESC")
    List<DriverLocation> findByDriverIdSince(@Param("driverId") UUID driverId, @Param("since") LocalDateTime since);

    @Query("SELECT dl FROM DriverLocation dl WHERE dl.timestamp >= :since")
    List<DriverLocation> findRecentLocations(@Param("since") LocalDateTime since);
}
