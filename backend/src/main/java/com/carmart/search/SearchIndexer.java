package com.carmart.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.bulk.BulkResponseItem;
import com.carmart.listing.Listing;
import com.carmart.listing.ListingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Drains search_outbox into Elasticsearch. Each run reloads current listing state, so duplicates and retries are
 * harmless; if Elasticsearch is down the transaction rolls back and rows wait for the next run.
 */
@Component
public class SearchIndexer {
    public static final String INDEX = "listings";
    private static final Logger log = LoggerFactory.getLogger(SearchIndexer.class);

    private final ElasticsearchClient es;
    private final JdbcTemplate jdbc;
    private final ListingRepository listings;
    private final SearchOutbox outbox;
    /** Draining before the explicit mapping exists would let Elasticsearch auto-create a dynamic one. */
    private volatile boolean indexReady;

    public SearchIndexer(ElasticsearchClient es, JdbcTemplate jdbc, ListingRepository listings, SearchOutbox outbox) {
        this.es = es;
        this.jdbc = jdbc;
        this.listings = listings;
        this.outbox = outbox;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void ensureIndex() throws IOException {
        if (es.indices().exists(e -> e.index(INDEX)).value()) {
            indexReady = true;
            return;
        }
        try (InputStream mapping = new ClassPathResource("search/listings-index.json").getInputStream()) {
            es.indices().create(c -> c.index(INDEX).withJson(mapping));
        }
        outbox.enqueueAll();
        indexReady = true;
        log.info("Created search index '{}' and queued a full reindex", INDEX);
    }

    @Scheduled(fixedDelayString = "${app.search.outbox-poll-ms:1000}")
    @Transactional
    public void drain() throws IOException {
        if (!indexReady) return;
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, listing_id FROM search_outbox ORDER BY id LIMIT 200 FOR UPDATE SKIP LOCKED");
        if (rows.isEmpty()) return;

        List<Long> rowIds = rows.stream().map(r -> ((Number) r.get("id")).longValue()).toList();
        List<Long> listingIds = rows.stream().map(r -> ((Number) r.get("listing_id")).longValue()).distinct().toList();
        Map<Long, Listing> current = listings.findAllWithPhotos(listingIds).stream()
                .collect(Collectors.toMap(Listing::getId, Function.identity()));

        var bulk = new BulkRequest.Builder().index(INDEX);
        for (Long id : listingIds) {
            Listing l = current.get(id);
            if (l != null && l.getStatus().searchable()) {
                bulk.operations(op -> op.index(i -> i.id(id.toString()).document(ListingDocument.from(l))));
            } else {
                bulk.operations(op -> op.delete(d -> d.id(id.toString())));
            }
        }
        var response = es.bulk(bulk.refresh(co.elastic.clients.elasticsearch._types.Refresh.True).build());
        List<BulkResponseItem> failed = response.items().stream()
                .filter(i -> i.error() != null && i.status() != 404) // deleting an absent doc is fine
                .toList();
        if (!failed.isEmpty()) {
            throw new IllegalStateException("Indexing failed for " + failed.size() + " listings: " + failed.getFirst().error().reason());
        }
        jdbc.update("DELETE FROM search_outbox WHERE id = ANY (?)", (Object) rowIds.toArray(Long[]::new));
    }
}
