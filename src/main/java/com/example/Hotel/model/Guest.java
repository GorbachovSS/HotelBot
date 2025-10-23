package com.example.Hotel.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Entity
@Table(name = "guests")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Guest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "passport", nullable = false)
    private String passport;

    @Column(name = "check_in", nullable = false)
    private LocalDate checkIn;

    @Column(name = "check_out", nullable = false)
    private LocalDate checkOut;

    @Column(name = "room_type", nullable = false)
    private String roomType;

    @Column(name = "services")
    private String services;  // Храним как строку, разделённую запятыми (или используйте JSON)

    // Конструктор для удобства
    public Guest(String fullName, String passport, LocalDate checkIn, LocalDate checkOut, String roomType, List<String> servicesList) {
        this.fullName = fullName;
        this.passport = passport;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.roomType = roomType;
        this.services = servicesList != null ? String.join(", ", servicesList) : "Без услуг";
    }
}
