package com.example.Hotel.service;

import com.example.Hotel.model.Guest;
import com.example.Hotel.repository.GuestRepository;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@AllArgsConstructor
public class GuestService {

    private final GuestRepository guestRepository;

    public Guest saveGuest(String fullName, String passport, String checkInStr, String checkOutStr, String roomType, List<String> services) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");  // Предполагаем формат даты
        LocalDate checkIn = LocalDate.parse(checkInStr, formatter);
        LocalDate checkOut = LocalDate.parse(checkOutStr, formatter);

        Guest guest = new Guest(fullName, passport, checkIn, checkOut, roomType, services);
        return guestRepository.save(guest);
    }
}
