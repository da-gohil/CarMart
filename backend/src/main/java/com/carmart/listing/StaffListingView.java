package com.carmart.listing;

import com.carmart.media.StorageService;

import java.time.Instant;

/** Staff view of one listing: the public detail plus moderation and locking fields. */
public record StaffListingView(ListingDetail listing, int version, String rejectionReason, Long createdById,
                               String createdBy, Instant updatedAt) {

    static StaffListingView of(Listing l) {
        var by = l.getCreatedBy();
        return new StaffListingView(ListingDetail.of(l), l.getVersion(), l.getRejectionReason(),
                by == null ? null : by.getId(), by == null ? null : by.getFullName(), l.getUpdatedAt());
    }

    /** A row in the staff and moderation tables. */
    public record Row(long id, String title, String status, Integer price, String rejectionReason, int photoCount,
                      String thumb, String createdBy, Instant updatedAt, int version) {
        static Row of(Listing l) {
            var photos = l.getPhotos();
            return new Row(l.getId(), l.title(), l.getStatus().name(), l.getPrice(), l.getRejectionReason(), photos.size(),
                    photos.isEmpty() ? null : StorageService.publicUrl(photos.getFirst().getThumbKey()),
                    l.getCreatedBy() == null ? null : l.getCreatedBy().getFullName(), l.getUpdatedAt(), l.getVersion());
        }
    }
}
