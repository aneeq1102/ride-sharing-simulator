package com.ridesharing.repository;

import com.ridesharing.entity.Driver;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DriverRepository extends JpaRepository<Driver, UUID> {

    List<Driver> findByStatus(Driver.DriverStatus status);

    @Query("SELECT d FROM Driver d WHERE d.status = 'ONLINE'")
    List<Driver> findAvailableDrivers();

    @Query("SELECT COUNT(d) FROM Driver d WHERE d.status = 'ONLINE'")
    long countOnlineDrivers();
}
