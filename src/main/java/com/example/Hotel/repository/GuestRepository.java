package com.example.Hotel.repository;

import com.example.Hotel.DTO.GuestWithAmenitiesDTO;
import com.example.Hotel.model.Guest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GuestRepository extends JpaRepository<Guest, Long> {
    List<Guest> findByFullNameContainingIgnoreCase(String fullName);
    List<Guest> findByPassport(String passport);

    @Query("SELECT g FROM Guest g LEFT JOIN g.amenities a WHERE LOWER(a.name) LIKE LOWER(CONCAT('%', :service, '%'))")
    List<Guest> findByAmenitiesContaining(@Param("service") String service);

    List<Guest> findByRoomTypeId(Long roomTypeId);
    List<Guest> findByRoomSubtypeId(Long roomSubtypeId);

    // Убрал @EntityGraph — с LAZY + @Transactional он не нужен
    Optional<Guest> findById(Long id);  // Теперь обычный метод, но amenities загрузятся в транзакции

    @Query(
            value = "SELECT g.id as id, g.full_name as fullName, g.passport as passport, " +
                    "GROUP_CONCAT(a.name) as amenitiesNames " +
                    "FROM guest g LEFT JOIN guest_amenities a ON g.id = a.guest_id " +
                    "WHERE g.id = :id " +
                    "GROUP BY g.id, g.full_name, g.passport",
            nativeQuery = true)
    GuestWithAmenitiesDTO findGuestWithAmenities(@Param("id") Long id);
    @Query("SELECT g FROM Guest g WHERE g.amenities IS EMPTY")
    List<Guest> findGuestsWithNoAmenities();

    List<Guest> findByAmenities_Id(Long amenityId);
}
