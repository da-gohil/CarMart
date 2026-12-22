package com.carmart.favorite;

import com.carmart.common.PageResponse;
import com.carmart.common.Text;
import com.carmart.listing.Listing;
import com.carmart.listing.ListingPhoto;
import com.carmart.listing.ListingRepository;
import com.carmart.media.StorageService;
import com.carmart.search.SearchResult.ListingCard;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Dream list and saved searches. Plain SQL: two small join tables need no entities. */
@Service
public class FavoriteService {
    static final int MAX_SAVED_SEARCHES = 50;
    /** The dream list keeps sold cars so they don't silently vanish; drafts and removed cars are hidden. */
    private static final String VISIBLE = "l.status IN ('PUBLISHED', 'RESERVED', 'SOLD')";

    private final JdbcTemplate jdbc;
    private final ListingRepository listings;

    public FavoriteService(JdbcTemplate jdbc, ListingRepository listings) {
        this.jdbc = jdbc;
        this.listings = listings;
    }

    public record SavedSearch(long id, String name, String query, Instant createdAt) {}

    @Transactional(readOnly = true)
    public PageResponse<ListingCard> favorites(long userId, int page, int size) {
        long total = jdbc.queryForObject("SELECT count(*) FROM favorites f JOIN listings l ON l.id = f.listing_id WHERE f.user_id = ? AND "
                + VISIBLE, Long.class, userId);
        List<Long> ids = jdbc.queryForList("SELECT f.listing_id FROM favorites f JOIN listings l ON l.id = f.listing_id WHERE f.user_id = ? AND "
                + VISIBLE + " ORDER BY f.created_at DESC, f.listing_id DESC LIMIT ? OFFSET ?", Long.class, userId, size, (long) page * size);
        Map<Long, Listing> byId = listings.findAllWithPhotos(ids).stream().collect(Collectors.toMap(Listing::getId, Function.identity()));
        return PageResponse.of(ids.stream().map(byId::get).map(FavoriteService::card).toList(), page, size, total);
    }

    public List<Long> favoriteIds(long userId) {
        return jdbc.queryForList("SELECT listing_id FROM favorites WHERE user_id = ? ORDER BY created_at DESC", Long.class, userId);
    }

    @Transactional
    public void addFavorite(long userId, long listingId) {
        boolean visible = listings.findById(listingId).map(l -> l.getStatus().publiclyVisible()).orElse(false);
        if (!visible) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found");
        jdbc.update("INSERT INTO favorites (user_id, listing_id) VALUES (?, ?) ON CONFLICT DO NOTHING", userId, listingId);
    }

    public void removeFavorite(long userId, long listingId) {
        jdbc.update("DELETE FROM favorites WHERE user_id = ? AND listing_id = ?", userId, listingId);
    }

    public List<SavedSearch> savedSearches(long userId) {
        return jdbc.query("SELECT id, name, query, created_at FROM saved_searches WHERE user_id = ? ORDER BY created_at DESC, id DESC LIMIT ?",
                (rs, i) -> new SavedSearch(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getTimestamp(4).toInstant()),
                userId, MAX_SAVED_SEARCHES);
    }

    @Transactional
    public SavedSearch saveSearch(long userId, String name, String query) {
        String clean = Text.clean(name);
        if (clean == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A name is required");
        // shortcut: two simultaneous saves can pass the cap check together; fine for a per-user soft limit.
        Long count = jdbc.queryForObject("SELECT count(*) FROM saved_searches WHERE user_id = ?", Long.class, userId);
        if (count >= MAX_SAVED_SEARCHES) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You can keep at most " + MAX_SAVED_SEARCHES + " saved searches");
        }
        String q = query == null ? "" : query.strip();
        return jdbc.queryForObject("INSERT INTO saved_searches (user_id, name, query) VALUES (?, ?, ?) RETURNING id, name, query, created_at",
                (rs, i) -> new SavedSearch(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getTimestamp(4).toInstant()),
                userId, clean, q);
    }

    public void deleteSearch(long userId, long id) {
        if (jdbc.update("DELETE FROM saved_searches WHERE id = ? AND user_id = ?", id, userId) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Saved search not found");
        }
    }

    static ListingCard card(Listing l) {
        return new ListingCard(l.getId(), l.title(), l.getMake(), l.getModel(), l.getTrimLevel(), l.getYear(), l.getMileage(),
                l.getPrice(), l.getBodyType().name(), l.getFuel().name(), l.getTransmission().name(), l.getDrivetrain().name(),
                l.getCondition().name(), l.getCity(), l.getState(), l.getStatus().name(),
                l.getPhotos().stream().limit(5).map(ListingPhoto::getThumbKey).map(StorageService::publicUrl).toList());
    }
}
