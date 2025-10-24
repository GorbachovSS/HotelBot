package com.example.Hotel.repository;

import com.example.Hotel.model.Guest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GuestRepository extends JpaRepository<Guest, Long> {
    List<Guest> findByFullNameContainingIgnoreCase(String fullName);
    List<Guest> findByPassport(String passport);
    @Query("SELECT g FROM Guest g JOIN g.amenities a WHERE LOWER(a.name) LIKE LOWER(CONCAT('%', :service, '%'))")
    List<Guest> findByAmenitiesContaining(@Param("service") String service);
    List<Guest> findByRoomTypeId(Long roomTypeId);
    List<Guest> findByRoomSubtypeId(Long roomSubtypeId);
}
