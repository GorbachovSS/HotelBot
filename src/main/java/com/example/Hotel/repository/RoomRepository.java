package com.example.Hotel.repository;

import com.example.Hotel.model.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {
    List<Room> findByIsAvailableTrueAndRoomTypeIdAndRoomSubtypeId(Long roomTypeId, Long roomSubtypeId);
    Optional<Room> findByRoomNumber(String roomNumber);
}
