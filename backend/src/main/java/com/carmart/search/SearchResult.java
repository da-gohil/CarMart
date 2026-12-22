package com.carmart.search;

import java.util.List;
import java.util.Map;

public record SearchResult(List<ListingCard> content, int page, int size, long totalElements, int totalPages,
                           Map<String, List<FacetBucket>> facets) {

    public record FacetBucket(String value, long count) {}

    public record ListingCard(long id, String title, String make, String model, String trim, int year, int mileage,
                              Integer price, String bodyType, String fuel, String transmission, String drivetrain,
                              String condition, String city, String state, String status, List<String> photos)
            implements java.io.Serializable {
        static ListingCard of(ListingDocument d) {
            return new ListingCard(d.id(), d.title(), d.make(), d.model(), d.trim(), d.year(), d.mileage(), d.price(),
                    d.bodyType(), d.fuel(), d.transmission(), d.drivetrain(), d.condition(), d.city(), d.state(),
                    d.status(), d.photos());
        }
    }
}
