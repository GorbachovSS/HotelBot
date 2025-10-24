package com.example.Hotel.service;

import com.example.Hotel.model.Room;
import com.example.Hotel.model.RoomType;
import com.example.Hotel.repository.RoomRepository;
import com.example.Hotel.repository.RoomTypeRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@AllArgsConstructor
public class RoomService {
    private final RoomRepository roomRepository;
    private final RoomTypeRepository roomTypeRepository;

    public List<Room> getAvailableRooms(Long roomTypeId, Long roomSubtypeId) {
        return roomRepository.findByIsAvailableTrueAndRoomTypeIdAndRoomSubtypeId(roomTypeId, roomSubtypeId);
    }

    public List<RoomType> getAllRoomTypes() {
        return roomTypeRepository.findAll();
    }
}
