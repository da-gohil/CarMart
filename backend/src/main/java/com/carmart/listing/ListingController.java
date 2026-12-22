package com.carmart.listing;

import com.carmart.search.ListingSearchService;
import com.carmart.search.SearchCriteria;
import com.carmart.search.SearchResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/listings")
@Validated
@Tag(name = "Listings (public)")
public class ListingController {
    private final ListingSearchService search;
    private final ListingQueryService queries;

    public ListingController(ListingSearchService search, ListingQueryService queries) {
        this.search = search;
        this.queries = queries;
    }

    @GetMapping
    @Operation(summary = "Search listings with filters, facets, sorting and pagination")
    public SearchResult search(@Valid @ModelAttribute SearchCriteria criteria) {
        return search.search(criteria);
    }

    @GetMapping("/{id}")
    public ListingDetail detail(@PathVariable long id, Authentication auth) {
        return visible(queries.detail(id), auth);
    }

    @GetMapping("/{id}/similar")
    public List<SearchResult.ListingCard> similar(@PathVariable long id, Authentication auth) {
        var d = visible(queries.detail(id), auth);
        return queries.similar(id, d.bodyType(), d.price());
    }

    @GetMapping("/compare")
    @Operation(summary = "Details for 2–3 listings, for the side-by-side comparison")
    public List<ListingDetail> compare(@RequestParam @Size(min = 1, max = 3) List<Long> ids, Authentication auth) {
        return ids.stream().distinct().map(id -> visible(queries.detail(id), auth)).toList();
    }

    /** Non-public statuses (pending, rejected, removed) look like 404 to everyone but staff. */
    static ListingDetail visible(ListingDetail d, Authentication auth) {
        boolean staff = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_AGENT") || a.getAuthority().equals("ROLE_ADMIN"));
        if (!staff && !ListingStatus.valueOf(d.status()).publiclyVisible()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found");
        }
        return d;
    }
}
