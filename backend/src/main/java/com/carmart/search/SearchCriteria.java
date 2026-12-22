package com.carmart.search;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Bound from GET /api/listings query parameters; repeated params (make=A&make=B) become lists. */
public record SearchCriteria(
        @Size(max = 100) String q,
        List<@Size(max = 40) String> make,
        List<@Size(max = 60) String> model,
        List<String> bodyType,
        List<String> fuel,
        List<String> transmission,
        List<String> drivetrain,
        List<String> condition,
        @Pattern(regexp = "[A-Z]{2}") String state,
        @Min(0) Integer priceMin,
        @Min(0) Integer priceMax,
        @Min(1950) Integer yearMin,
        @Max(2100) Integer yearMax,
        @Min(0) Integer mileageMax,
        @Pattern(regexp = "relevance|newest|price_asc|price_desc|mileage_asc|year_desc") String sort,
        @Min(0) @Max(400) Integer page,
        @Min(1) @Max(50) Integer size) {

    /** Elasticsearch refuses from + size beyond 10,000 hits (index.max_result_window). */
    @jakarta.validation.constraints.AssertTrue(message = "page is too deep; narrow the search with filters")
    public boolean isWithinResultWindow() {
        return (pageOrDefault() + 1) * sizeOrDefault() <= 10_000;
    }

    public int pageOrDefault() { return page == null ? 0 : page; }
    public int sizeOrDefault() { return size == null ? 24 : size; }
    public String sortOrDefault() { return sort == null ? "relevance" : sort; }

    public static SearchCriteria empty() {
        return new SearchCriteria(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }
}
