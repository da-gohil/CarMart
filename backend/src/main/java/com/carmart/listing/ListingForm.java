package com.carmart.listing;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.time.Year;
import java.util.List;
import java.util.Set;

/** Create/edit payload for staff. {@code version} is required on edit (optimistic locking) and ignored on create. */
public record ListingForm(
        Integer version,
        @NotBlank @Pattern(regexp = "^[A-HJ-NPR-Za-hj-npr-z0-9]{17}$", message = "must be 17 characters (no I, O or Q)") String vin,
        @NotBlank @Size(max = 40) String make,
        @NotBlank @Size(max = 60) String model,
        @Size(max = 80) String trim,
        @NotNull BodyType bodyType,
        @NotNull Fuel fuel,
        @NotNull Transmission transmission,
        @NotNull Drivetrain drivetrain,
        @NotNull @Min(1950) Integer year,
        @NotNull @Min(0) @Max(2_000_000) Integer mileage,
        @Positive @Max(10_000_000) Integer price,
        @NotNull Condition condition,
        @Size(max = 30) String exteriorColor,
        @Size(max = 30) String interiorColor,
        @Size(max = 80) String engine,
        @Min(1) @Max(2000) Short horsepower,
        @Min(1) @Max(300) Short mpgCity,
        @Min(1) @Max(300) Short mpgHwy,
        @Min(1) @Max(15) Short seats,
        @Min(0) @Max(30) Short owners,
        Boolean accidentFree,
        @NotBlank String state,
        @NotBlank @Size(max = 60) String city,
        @Size(max = 5000) String description,
        @Size(max = 40) List<@NotBlank @Size(max = 60) String> features) {

    static final Set<String> US_STATES = Set.of("AL", "AK", "AZ", "AR", "CA", "CO", "CT", "DE", "DC", "FL", "GA", "HI",
            "ID", "IL", "IN", "IA", "KS", "KY", "LA", "ME", "MD", "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH",
            "NJ", "NM", "NY", "NC", "ND", "OH", "OK", "OR", "PA", "RI", "SC", "SD", "TN", "TX", "UT", "VT", "VA", "WA",
            "WV", "WI", "WY");

    @Schema(hidden = true)
    @AssertTrue(message = "must be a 2-letter US state code")
    public boolean isStateValid() {
        return state == null || US_STATES.contains(state.toUpperCase());
    }

    @Schema(hidden = true)
    @AssertTrue(message = "cannot be later than next year")
    public boolean isYearValid() {
        return year == null || year <= Year.now().getValue() + 1;
    }
}
