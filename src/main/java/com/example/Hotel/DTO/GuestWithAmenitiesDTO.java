package com.example.Hotel.DTO;

public class GuestWithAmenitiesDTO {
    private Long id;
    private String fullName;
    private String passport;
    private String amenitiesNames;

    public GuestWithAmenitiesDTO(Long id, String fullName, String passport, String amenitiesNames) {
        this.id = id;
        this.fullName = fullName;
        this.passport = passport;
        this.amenitiesNames = amenitiesNames;
    }

    // Геттеры и сеттеры
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getPassport() { return passport; }
    public void setPassport(String passport) { this.passport = passport; }

    public String getAmenitiesNames() { return amenitiesNames; }
    public void setAmenitiesNames(String amenitiesNames) { this.amenitiesNames = amenitiesNames; }
}