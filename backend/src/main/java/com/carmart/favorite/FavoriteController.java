package com.carmart.favorite;

import com.carmart.auth.AppUserDetails;
import com.carmart.common.PageResponse;
import com.carmart.search.SearchResult.ListingCard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/me")
@Validated
@Tag(name = "Dream list & saved searches")
public class FavoriteController {
    private final FavoriteService service;

    public FavoriteController(FavoriteService service) { this.service = service; }

    public record SavedSearchRequest(@NotBlank @Size(max = 80) String name,
                                     @Size(max = 1000) @Pattern(regexp = "^[^?].*|^$", message = "must not start with '?'") String query) {}

    @GetMapping("/favorites")
    @Operation(summary = "Dream list, newest first (sold cars stay, marked SOLD)")
    public PageResponse<ListingCard> favorites(@RequestParam(defaultValue = "0") @Min(0) int page,
                                               @RequestParam(defaultValue = "24") @Min(1) @Max(50) int size,
                                               @AuthenticationPrincipal AppUserDetails me) {
        return service.favorites(me.id(), page, size);
    }

    @GetMapping("/favorites/ids")
    @Operation(summary = "Ids of every favorited listing, for heart buttons")
    public List<Long> favoriteIds(@AuthenticationPrincipal AppUserDetails me) {
        return service.favoriteIds(me.id());
    }

    @PutMapping("/favorites/{listingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(@PathVariable long listingId, @AuthenticationPrincipal AppUserDetails me) {
        service.addFavorite(me.id(), listingId);
    }

    @DeleteMapping("/favorites/{listingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable long listingId, @AuthenticationPrincipal AppUserDetails me) {
        service.removeFavorite(me.id(), listingId);
    }

    @GetMapping("/saved-searches")
    public List<FavoriteService.SavedSearch> savedSearches(@AuthenticationPrincipal AppUserDetails me) {
        return service.savedSearches(me.id());
    }

    @PostMapping("/saved-searches")
    @ResponseStatus(HttpStatus.CREATED)
    public FavoriteService.SavedSearch save(@Valid @RequestBody SavedSearchRequest body, @AuthenticationPrincipal AppUserDetails me) {
        return service.saveSearch(me.id(), body.name(), body.query());
    }

    @DeleteMapping("/saved-searches/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSearch(@PathVariable long id, @AuthenticationPrincipal AppUserDetails me) {
        service.deleteSearch(me.id(), id);
    }
}
