package com.example.Hotel.repository;

import com.example.Hotel.model.Guest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GuestRepository extends JpaRepository<Guest, Long> {
    // Здесь можно добавить кастомные запросы, если нужно, например, поиск по паспорту
}
