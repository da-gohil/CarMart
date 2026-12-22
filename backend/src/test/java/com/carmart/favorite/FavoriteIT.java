package com.carmart.favorite;

import com.carmart.IntegrationTest;
import com.carmart.TestData;
import com.carmart.admin.StaffBrowser;
import com.carmart.listing.BodyType;
import com.carmart.listing.Fuel;
import com.carmart.listing.ListingStatus;
import com.carmart.user.Role;
import com.carmart.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("unchecked")
class FavoriteIT extends IntegrationTest {
    @Autowired TestRestTemplate http;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired TestData data;

    @Test
    void favoritesAreIdempotentAndKeepSoldCars() {
        var me = StaffBrowser.signedIn(http, users, encoder, Role.CUSTOMER);
        long car = data.listing("Fav", "One", BodyType.SEDAN, Fuel.GASOLINE, 20000, ListingStatus.PUBLISHED).getId();
        long sold = data.listing("Fav", "Two", BodyType.SUV, Fuel.HYBRID, 30000, ListingStatus.SOLD).getId();
        long pending = data.listing("Fav", "Three", BodyType.SUV, Fuel.HYBRID, 30000, ListingStatus.PENDING).getId();

        for (int i = 0; i < 2; i++) {
            assertThat(me.call(HttpMethod.PUT, "/api/me/favorites/" + car, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }
        assertThat(me.call(HttpMethod.PUT, "/api/me/favorites/" + sold, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(me.call(HttpMethod.PUT, "/api/me/favorites/" + pending, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        var ids = me.exchange(HttpMethod.GET, "/api/me/favorites/ids", null, org.springframework.http.MediaType.APPLICATION_JSON, List.class);
        assertThat(ids.getBody()).containsExactly((int) sold, (int) car);

        var page = me.call(HttpMethod.GET, "/api/me/favorites", null).getBody();
        assertThat(page).containsEntry("totalElements", 2);
        assertThat((List<Map<String, Object>>) page.get("content")).extracting(c -> c.get("status")).containsExactly("SOLD", "PUBLISHED");

        for (int i = 0; i < 2; i++) {
            assertThat(me.call(HttpMethod.DELETE, "/api/me/favorites/" + car, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }
        assertThat(me.call(HttpMethod.GET, "/api/me/favorites", null).getBody()).containsEntry("totalElements", 1);
        assertThat(http.getForEntity("/api/me/favorites", Map.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void savedSearchesBelongToTheirOwner() {
        var me = StaffBrowser.signedIn(http, users, encoder, Role.CUSTOMER);
        var other = StaffBrowser.signedIn(http, users, encoder, Role.CUSTOMER);

        var created = me.call(HttpMethod.POST, "/api/me/saved-searches", Map.of("name", "<i>Cheap</i> SUVs", "query", "bodyType=SUV&priceMax=20000"));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).containsEntry("name", "Cheap SUVs").containsEntry("query", "bodyType=SUV&priceMax=20000");
        long id = ((Number) created.getBody().get("id")).longValue();

        assertThat(me.call(HttpMethod.POST, "/api/me/saved-searches", Map.of("name", "x", "query", "?make=BMW")).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        var list = me.exchange(HttpMethod.GET, "/api/me/saved-searches", null, org.springframework.http.MediaType.APPLICATION_JSON, List.class);
        assertThat(list.getBody()).hasSize(1);

        assertThat(other.call(HttpMethod.DELETE, "/api/me/saved-searches/" + id, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(me.call(HttpMethod.DELETE, "/api/me/saved-searches/" + id, null).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(me.call(HttpMethod.DELETE, "/api/me/saved-searches/" + id, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
