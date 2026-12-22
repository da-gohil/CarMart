package com.carmart.search;

import com.carmart.listing.Listing;
import com.carmart.listing.ListingPhoto;
import com.carmart.media.StorageService;

import java.time.Instant;
import java.util.List;

/** The Elasticsearch document; also the card payload, so result pages need no Postgres round trip. */
public record ListingDocument(
        long id, String title, String make, String model, String trim, String bodyType, String fuel,
        String transmission, String drivetrain, String condition, String exteriorColor, String description,
        List<String> features, int year, int mileage, Integer price, String state, String city, String status,
        List<String> photos, Instant publishedAt) {

    static ListingDocument from(Listing l) {
        return new ListingDocument(l.getId(), l.title(), l.getMake(), l.getModel(), l.getTrimLevel(),
                l.getBodyType().name(), l.getFuel().name(), l.getTransmission().name(), l.getDrivetrain().name(),
                l.getCondition().name(), l.getExteriorColor(), l.getDescription(), l.getFeatures(), l.getYear(),
                l.getMileage(), l.getPrice(), l.getState(), l.getCity(), l.getStatus().name(),
                l.getPhotos().stream().limit(5).map(ListingPhoto::getThumbKey).map(StorageService::publicUrl).toList(),
                l.getPublishedAt());
    }
}
