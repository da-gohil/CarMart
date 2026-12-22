package com.carmart.search;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Call inside the transaction that changes a listing; the row commits (or rolls back) with it. */
@Component
public class SearchOutbox {
    private final JdbcTemplate jdbc;

    public SearchOutbox(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void enqueue(long listingId) {
        jdbc.update("INSERT INTO search_outbox (listing_id) VALUES (?)", listingId);
    }

    public void enqueueAll() {
        jdbc.update("INSERT INTO search_outbox (listing_id) SELECT id FROM listings");
    }
}
