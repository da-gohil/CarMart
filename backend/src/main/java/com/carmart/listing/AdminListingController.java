package com.carmart.listing;

import com.carmart.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/listings")
@Validated
@Tag(name = "Moderation (admin)")
public class AdminListingController {
    private final ListingAdminService service;

    public AdminListingController(ListingAdminService service) { this.service = service; }

    public record RejectRequest(@NotBlank @Size(max = 500) String reason) {}
    public record StatusRequest(@NotNull ListingStatus status) {}

    @GetMapping
    public PageResponse<StaffListingView.Row> queue(@RequestParam(defaultValue = "PENDING") ListingStatus status,
                                                    @RequestParam(defaultValue = "0") @Min(0) int page,
                                                    @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.moderationQueue(status, page, size);
    }

    @PostMapping("/{id}/approve")
    public StaffListingView approve(@PathVariable long id, @Valid @RequestBody ApproveRequest body) {
        return service.approve(id, body.version());
    }

    /** The version the admin reviewed, so a later agent edit can't be published unseen. */
    public record ApproveRequest(@jakarta.validation.constraints.NotNull Integer version) {}

    @PostMapping("/{id}/reject")
    public StaffListingView reject(@PathVariable long id, @Valid @RequestBody RejectRequest body) {
        return service.reject(id, body.reason());
    }

    @PostMapping("/{id}/remove")
    public StaffListingView remove(@PathVariable long id) { return service.remove(id); }

    @PostMapping("/{id}/status")
    public StaffListingView status(@PathVariable long id, @Valid @RequestBody StatusRequest body) {
        return service.setStatus(id, body.status());
    }
}
