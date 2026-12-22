package com.carmart.search;

import com.carmart.IntegrationTest;
import com.carmart.TestData;
import com.carmart.listing.BodyType;
import com.carmart.listing.Fuel;
import com.carmart.listing.ListingStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SearchIT extends IntegrationTest {

    @Autowired TestData data;
    @Autowired SearchIndexer indexer;
    @Autowired TestRestTemplate http;
    long pendingId;
    long soldId;

    @BeforeAll
    void seed() throws Exception {
        indexer.ensureIndex();
        data.listing("Zephyr", "Breeze", BodyType.SEDAN, Fuel.GASOLINE, 21000, ListingStatus.PUBLISHED);
        data.listing("Zephyr", "Gale", BodyType.SUV, Fuel.HYBRID, 34000, ListingStatus.PUBLISHED);
        data.listing("Quasar", "Nova", BodyType.SUV, Fuel.ELECTRIC, 52000, ListingStatus.RESERVED);
        data.listing("Quasar", "Pulsar", BodyType.SEDAN, Fuel.ELECTRIC, null, ListingStatus.PUBLISHED);
        soldId = data.listing("Quasar", "Comet", BodyType.SUV, Fuel.GASOLINE, 30000, ListingStatus.SOLD).getId();
        pendingId = data.listing("Zephyr", "Draft", BodyType.SEDAN, Fuel.GASOLINE, 10000, ListingStatus.PENDING).getId();
        indexer.drain();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> get(String query) {
        return http.getForObject("/api/listings?" + query, Map.class);
    }

    @Test
    void onlyPublishedAndReservedAreSearchable() {
        var res = get("make=Zephyr&make=Quasar");
        assertThat(res.get("totalElements")).isEqualTo(4);
    }

    @Test
    void facetCountsIgnoreTheirOwnSelection() {
        var res = get("make=Zephyr");
        assertThat(res.get("totalElements")).isEqualTo(2);
        var makes = (List<Map<String, Object>>) ((Map<String, Object>) res.get("facets")).get("make");
        // Quasar is still offered (with its count) even though only Zephyr is selected.
        assertThat(makes).extracting(m -> m.get("value")).contains("Zephyr", "Quasar");
        var fuels = (List<Map<String, Object>>) ((Map<String, Object>) res.get("facets")).get("fuel");
        assertThat(fuels).extracting(m -> m.get("value")).containsExactlyInAnyOrder("GASOLINE", "HYBRID");
    }

    @Test
    void fullTextIsFuzzy() {
        var res = get("q=zephir%20gale");
        assertThat((List<?>) res.get("content")).hasSize(1);
    }

    @Test
    void priceAscendingPutsCallForPriceLast() {
        var content = (List<Map<String, Object>>) get("make=Zephyr&make=Quasar&sort=price_asc").get("content");
        assertThat(content).extracting(m -> m.get("price")).containsExactly(21000, 34000, 52000, null);
    }

    @Test
    void rangeFilters() {
        assertThat(get("make=Zephyr&make=Quasar&priceMin=30000&priceMax=60000").get("totalElements")).isEqualTo(2);
    }

    @Test
    void soldDetailStaysReachableButPendingIsHidden() {
        assertThat(http.getForEntity("/api/listings/" + soldId, Map.class).getBody()).containsEntry("status", "SOLD");
        assertThat(http.getForEntity("/api/listings/" + pendingId, Map.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void invalidParamsAreProblemDetails() {
        var res = http.getForEntity("/api/listings?size=500", Map.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getHeaders().getContentType().toString()).contains("problem+json");
    }
}
