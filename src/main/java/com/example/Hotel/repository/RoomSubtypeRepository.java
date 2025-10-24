package com.example.Hotel.repository;

import com.example.Hotel.model.RoomSubtype;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RoomSubtypeRepository extends JpaRepository<RoomSubtype, Long> {
    List<RoomSubtype> findByRoomTypeId(Long roomTypeId);
}
