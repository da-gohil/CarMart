package com.carmart.listing;

import com.carmart.search.ListingSearchService;
import com.carmart.search.SearchCriteria;
import com.carmart.search.SearchResult;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class ListingQueryService {
    public static final String DETAIL_CACHE = "listing";
    public static final String SIMILAR_CACHE = "similar";

    private final ListingRepository listings;
    private final ListingSearchService search;

    public ListingQueryService(ListingRepository listings, ListingSearchService search) {
        this.listings = listings;
        this.search = search;
    }

    @Cacheable(DETAIL_CACHE)
    @Transactional(readOnly = true)
    public ListingDetail detail(long id) {
        return listings.findWithPhotos(id).map(ListingDetail::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found"));
    }

    /** Same body type, priced within ±30% (falls back to body type alone), excluding the car itself. */
    @Cacheable(SIMILAR_CACHE)
    public ArrayList<SearchResult.ListingCard> similar(long id, String bodyType, Integer price) {
        var result = new ArrayList<SearchResult.ListingCard>();
        if (price != null) {
            result.addAll(search.search(criteria(bodyType, (int) (price * 0.7), (int) (price * 1.3))).content());
        }
        if (result.stream().filter(c -> c.id() != id).count() < 4) {
            search.search(criteria(bodyType, null, null)).content().stream()
                    .filter(c -> result.stream().noneMatch(r -> r.id() == c.id())).forEach(result::add);
        }
        result.removeIf(c -> c.id() == id);
        return new ArrayList<>(result.subList(0, Math.min(4, result.size())));
    }

    private static SearchCriteria criteria(String bodyType, Integer priceMin, Integer priceMax) {
        return new SearchCriteria(null, null, null, List.of(bodyType), null, null, null, null, null,
                priceMin, priceMax, null, null, null, "newest", 0, 8);
    }
}
