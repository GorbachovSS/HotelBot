package com.example.Hotel.service;

import com.example.Hotel.model.*;
import com.example.Hotel.repository.*;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;  // Добавлено для поддержки транзакций и lazy loading

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
@AllArgsConstructor
public class GuestService {

    private final GuestRepository guestRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomSubtypeRepository roomSubtypeRepository;
    private final RoomRepository roomRepository;
    private final AmenityRepository amenityRepository;

    public Guest saveGuest(String fullName, String passport, String phone, String checkIn, String checkOut, Long roomTypeId, Long roomSubtypeId, String roomNumber, List<Long> amenityIds) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        LocalDate checkInDate = LocalDate.parse(checkIn, formatter);
        LocalDate checkOutDate = LocalDate.parse(checkOut, formatter);

        RoomType roomType = roomTypeRepository.findById(roomTypeId).orElseThrow(() -> new RuntimeException("Тип комнаты не найден"));
        RoomSubtype roomSubtype = roomSubtypeRepository.findById(roomSubtypeId).orElseThrow(() -> new RuntimeException("Подтип комнаты не найден"));
        Room room = null;
        if (roomNumber != null && !roomNumber.isEmpty()) {
            room = roomRepository.findByRoomNumber(roomNumber).orElseThrow(() -> new RuntimeException("Номер не найден"));
            if (!room.getIsAvailable()) throw new RuntimeException("Номер занят");
            room.setIsAvailable(false);
            roomRepository.save(room);
        }

        List<Amenity> amenities = amenityIds.stream()
                .map(id -> amenityRepository.findById(id).orElseThrow(() -> new RuntimeException("Услуга не найдена")))
                .collect(Collectors.toList());

        Guest guest = new Guest();
        guest.setFullName(fullName);
        guest.setPassport(passport);
        guest.setPhone(phone);
        guest.setCheckIn(checkInDate);
        guest.setCheckOut(checkOutDate);
        guest.setRoomType(roomType);
        guest.setRoomSubtype(roomSubtype);
        guest.setRoom(room);
        guest.setAmenities(amenities);

        return guestRepository.save(guest);
    }

    @Transactional(readOnly = true)  // Добавлено для lazy loading amenities при поиске
    public List<Guest> findGuestsByName(String name) {
        return guestRepository.findByFullNameContainingIgnoreCase(name);
    }

    @Transactional(readOnly = true)  // Добавлено для lazy loading amenities при поиске
    public List<Guest> findGuestsByPassport(String passport) {
        return guestRepository.findByPassport(passport);
    }

    @Transactional(readOnly = true)  // Добавлено для lazy loading amenities при поиске по ID
    public Guest findGuestById(Long id) {
        return guestRepository.findById(id).orElse(null);
    }

    @Transactional(readOnly = true)  // Добавлено для lazy loading amenities
    public List<Guest> findGuestsByService(String service) {
        return guestRepository.findByAmenitiesContaining(service);
    }

    @Transactional(readOnly = true)  // Добавлено для lazy loading amenities при форматировании
    public String formatGuestCard(Guest guest) {
        String amenitiesStr = guest.getAmenities() != null && !guest.getAmenities().isEmpty()
                ? guest.getAmenities().stream().map(Amenity::getName).collect(Collectors.joining(", "))
                : "Без услуг";
        return "Карточка гостя:\n" +
                "ID: " + guest.getId() + "\n" +
                "ФИО: " + guest.getFullName() + "\n" +
                "Паспорт: " + guest.getPassport() + "\n" +
                "Телефон: " + (guest.getPhone() != null ? guest.getPhone() : "Не указан") + "\n" +
                "Дата заезда: " + guest.getCheckIn().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) + "\n" +
                "Дата выезда: " + guest.getCheckOut().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) + "\n" +
                "Тип комнаты: " + guest.getRoomType().getName() + "\n" +
                "Подтип комнаты: " + guest.getRoomSubtype().getTypeName() + "\n" +
                "Номер: " + (guest.getRoom() != null ? guest.getRoom().getRoomNumber() : "Не назначен") + "\n" +
                "Услуги: " + amenitiesStr;
    }
}
