package com.carmart.listing;

import com.carmart.auth.AppUserDetails;
import com.carmart.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/staff/listings")
@Validated
@Tag(name = "Listings (staff)")
public class StaffListingController {
    private final ListingAdminService service;

    public StaffListingController(ListingAdminService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a listing: PENDING for agents, PUBLISHED for admins")
    public StaffListingView create(@Valid @RequestBody ListingForm form, @AuthenticationPrincipal AppUserDetails me) {
        return service.create(form, me);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit a listing; an agent's edit sends it back to moderation")
    public StaffListingView update(@PathVariable long id, @Valid @RequestBody ListingForm form,
                                   @AuthenticationPrincipal AppUserDetails me) {
        return service.update(id, form, me);
    }

    @GetMapping
    @Operation(summary = "Listings table: agents see their own, admins see all (or mine=true)")
    public PageResponse<StaffListingView.Row> list(@RequestParam(required = false) ListingStatus status,
                                                   @RequestParam(defaultValue = "false") boolean mine,
                                                   @RequestParam(defaultValue = "0") @Min(0) int page,
                                                   @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size,
                                                   @AuthenticationPrincipal AppUserDetails me) {
        return service.list(status, mine, page, size, me);
    }

    @GetMapping("/{id}")
    public StaffListingView get(@PathVariable long id, @AuthenticationPrincipal AppUserDetails me) {
        return service.get(id, me);
    }

    @PostMapping(path = "/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a JPEG or PNG photo (max 20 per listing)")
    public StaffListingView addPhoto(@PathVariable long id, @RequestParam("file") MultipartFile file,
                                     @AuthenticationPrincipal AppUserDetails me) {
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "The upload could not be read");
        }
        return service.addPhoto(id, bytes, me);
    }

    @DeleteMapping("/{id}/photos/{photoId}")
    public StaffListingView deletePhoto(@PathVariable long id, @PathVariable long photoId,
                                        @AuthenticationPrincipal AppUserDetails me) {
        return service.deletePhoto(id, photoId, me);
    }
}
