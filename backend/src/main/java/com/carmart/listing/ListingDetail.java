package com.carmart.listing;

import com.carmart.media.StorageService;

import java.io.Serializable;
import java.time.Instant;
import java.util.List;

/** Public detail view; Serializable because it is cached in Redis. */
public record ListingDetail(
        long id, String title, String vin, String make, String model, String trim, String bodyType, String fuel,
        String transmission, String drivetrain, int year, int mileage, Integer price, String condition,
        String exteriorColor, String interiorColor, String engine, Short horsepower, Short mpgCity, Short mpgHwy,
        Short seats, Short owners, Boolean accidentFree, String state, String city, String description,
        List<String> features, String status, Instant publishedAt, List<Photo> photos) implements Serializable {

    public record Photo(long id, String thumb, String large) implements Serializable {}

    public static ListingDetail of(Listing l) {
        return new ListingDetail(l.getId(), l.title(), l.getVin(), l.getMake(), l.getModel(), l.getTrimLevel(),
                l.getBodyType().name(), l.getFuel().name(), l.getTransmission().name(), l.getDrivetrain().name(),
                l.getYear(), l.getMileage(), l.getPrice(), l.getCondition().name(), l.getExteriorColor(),
                l.getInteriorColor(), l.getEngine(), l.getHorsepower(), l.getMpgCity(), l.getMpgHwy(), l.getSeats(),
                l.getOwners(), l.getAccidentFree(), l.getState(), l.getCity(), l.getDescription(),
                List.copyOf(l.getFeatures()), l.getStatus().name(), l.getPublishedAt(),
                l.getPhotos().stream().map(p -> new Photo(p.getId(), StorageService.publicUrl(p.getThumbKey()),
                        StorageService.publicUrl(p.getLargeKey()))).toList());
    }
}
