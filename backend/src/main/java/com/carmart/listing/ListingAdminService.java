package com.carmart.listing;

import com.carmart.auth.AppUserDetails;
import com.carmart.common.PageResponse;
import com.carmart.common.Text;
import com.carmart.media.ImageService;
import com.carmart.media.StorageService;
import com.carmart.search.SearchOutbox;
import com.carmart.user.UserRepository;
import org.springframework.cache.CacheManager;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Staff writes to listings (create, edit, photos) and admin moderation. Every write re-indexes and evicts the cache. */
@Service
public class ListingAdminService {
    static final int MAX_PHOTOS = 20;

    private final ListingRepository listings;
    private final UserRepository users;
    private final SearchOutbox outbox;
    private final ImageService images;
    private final StorageService storage;
    private final CacheManager caches;

    public ListingAdminService(ListingRepository listings, UserRepository users, SearchOutbox outbox,
                               ImageService images, StorageService storage, CacheManager caches) {
        this.listings = listings;
        this.users = users;
        this.outbox = outbox;
        this.images = images;
        this.storage = storage;
        this.caches = caches;
    }

    // --- staff

    @Transactional
    public StaffListingView create(ListingForm f, AppUserDetails me) {
        String vin = f.vin().toUpperCase();
        if (listings.existsByVin(vin)) throw new ResponseStatusException(HttpStatus.CONFLICT, "A listing with this VIN already exists");
        var l = new Listing(vin, me.isAdmin() ? ListingStatus.PUBLISHED : ListingStatus.PENDING, users.getReferenceById(me.id()));
        apply(l, f);
        listings.saveAndFlush(l);
        changed(l);
        return StaffListingView.of(l);
    }

    @Transactional
    public StaffListingView update(long id, ListingForm f, AppUserDetails me) {
        var l = editable(id, me);
        if (f.version() == null || f.version() != l.getVersion()) {
            throw new OptimisticLockingFailureException("Stale listing version");
        }
        apply(l, f);
        if (!me.isAdmin()) l.transitionTo(ListingStatus.PENDING); // agents' edits are re-moderated
        l.touch();
        listings.saveAndFlush(l);
        changed(l);
        return StaffListingView.of(l);
    }

    @Transactional(readOnly = true)
    public PageResponse<StaffListingView.Row> list(ListingStatus status, boolean mine, int page, int size, AppUserDetails me) {
        Long owner = me.isAdmin() && !mine ? null : me.id();
        return rows(listings.findForStaff(status, owner, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt"))));
    }

    @Transactional(readOnly = true)
    public StaffListingView get(long id, AppUserDetails me) {
        var l = load(id);
        checkOwner(l, me);
        return StaffListingView.of(l);
    }

    @Transactional
    public StaffListingView addPhoto(long id, byte[] upload, AppUserDetails me) {
        var l = editable(id, me);
        if (l.getPhotos().size() >= MAX_PHOTOS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A listing can have at most " + MAX_PHOTOS + " photos");
        }
        var r = images.process(upload);
        String base = "listings/" + id + "/" + UUID.randomUUID();
        List<String> keys = List.of(base + "-thumb.jpg", base + "-large.jpg");
        onRollback(() -> storage.delete(keys)); // registered first: a failed second put must not orphan the first
        storage.put(keys.get(0), r.thumb(), "image/jpeg");
        storage.put(keys.get(1), r.large(), "image/jpeg");
        l.addPhoto(keys.get(0), keys.get(1));
        if (!me.isAdmin()) l.transitionTo(ListingStatus.PENDING); // new photos are re-moderated like any agent edit
        l.touch();
        listings.saveAndFlush(l);
        changed(l);
        return StaffListingView.of(l);
    }

    @Transactional
    public StaffListingView deletePhoto(long id, long photoId, AppUserDetails me) {
        var l = editable(id, me);
        var photo = l.getPhotos().stream().filter(p -> p.getId() == photoId).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Photo not found"));
        l.getPhotos().remove(photo);
        for (int i = 0; i < l.getPhotos().size(); i++) l.getPhotos().get(i).setPosition((short) i);
        l.touch();
        listings.saveAndFlush(l);
        changed(l);
        List<String> keys = List.of(photo.getThumbKey(), photo.getLargeKey());
        afterCommit(() -> storage.delete(keys));
        return StaffListingView.of(l);
    }

    // --- admin moderation

    @Transactional(readOnly = true)
    public PageResponse<StaffListingView.Row> moderationQueue(ListingStatus status, int page, int size) {
        // Oldest first, so the queue is worked in submission order.
        return rows(listings.findForStaff(status, null, PageRequest.of(page, size, Sort.by("updatedAt"))));
    }

    @Transactional
    public StaffListingView approve(long id, int reviewedVersion) {
        var l = load(id);
        if (l.getVersion() != reviewedVersion) {
            throw new OptimisticLockingFailureException("The listing changed after you opened it; reload and review again");
        }
        if (l.getStatus() != ListingStatus.PENDING) throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending listings can be approved");
        l.transitionTo(ListingStatus.PUBLISHED);
        return saved(l);
    }

    @Transactional
    public StaffListingView reject(long id, String reason) {
        var l = load(id);
        String clean = Text.clean(reason);
        if (clean == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A rejection reason is required");
        l.reject(clean);
        return saved(l);
    }

    @Transactional
    public StaffListingView remove(long id) {
        var l = load(id);
        l.transitionTo(ListingStatus.REMOVED);
        return saved(l);
    }

    /** Reserve or re-publish. SOLD is set by selling through an inquiry. */
    @Transactional
    public StaffListingView setStatus(long id, ListingStatus status) {
        if (status != ListingStatus.PUBLISHED && status != ListingStatus.RESERVED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be PUBLISHED or RESERVED");
        }
        var l = load(id);
        l.transitionTo(status);
        return saved(l);
    }

    // --- helpers

    private StaffListingView saved(Listing l) {
        listings.saveAndFlush(l);
        changed(l);
        return StaffListingView.of(l);
    }

    private Listing load(long id) {
        return listings.findWithPhotos(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found"));
    }

    /** Agents may change only their own listings, and not once reserved, sold or removed. */
    Listing editable(long id, AppUserDetails me) {
        var l = load(id);
        checkOwner(l, me);
        // RESERVED too: re-moderation would hide a car a customer has reserved and later re-list it as available.
        if (!me.isAdmin() && (l.getStatus() == ListingStatus.SOLD || l.getStatus() == ListingStatus.REMOVED
                || l.getStatus() == ListingStatus.RESERVED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A " + l.getStatus() + " listing can no longer be edited");
        }
        return l;
    }

    private static void checkOwner(Listing l, AppUserDetails me) {
        if (me.isAdmin()) return;
        if (l.getCreatedBy() == null || !Objects.equals(l.getCreatedBy().getId(), me.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only manage your own listings");
        }
    }

    private PageResponse<StaffListingView.Row> rows(org.springframework.data.domain.Page<Listing> page) {
        // Loads every row's photos in one query; the page's managed entities get their collections initialized.
        if (page.hasContent()) listings.findAllWithPhotos(page.map(Listing::getId).getContent());
        return PageResponse.of(page, StaffListingView.Row::of);
    }

    private static void apply(Listing l, ListingForm f) {
        l.setMake(required(f.make(), "make"));
        l.setModel(required(f.model(), "model"));
        l.setTrimLevel(Text.clean(f.trim()));
        l.setBodyType(f.bodyType());
        l.setFuel(f.fuel());
        l.setTransmission(f.transmission());
        l.setDrivetrain(f.drivetrain());
        l.setYear(f.year().shortValue());
        l.setMileage(f.mileage());
        l.setPrice(f.price());
        l.setCondition(f.condition());
        l.setExteriorColor(Text.clean(f.exteriorColor()));
        l.setInteriorColor(Text.clean(f.interiorColor()));
        l.setEngine(Text.clean(f.engine()));
        l.setHorsepower(f.horsepower());
        l.setMpgCity(f.mpgCity());
        l.setMpgHwy(f.mpgHwy());
        l.setSeats(f.seats());
        l.setOwners(f.owners());
        l.setAccidentFree(f.accidentFree());
        l.setState(f.state().toUpperCase());
        l.setCity(required(f.city(), "city"));
        l.setDescription(Text.clean(f.description()));
        l.setFeatures(f.features() == null ? List.of()
                : f.features().stream().map(Text::clean).filter(Objects::nonNull).distinct().toList());
    }

    private static String required(String value, String field) {
        String clean = Text.clean(value);
        if (clean == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " must not be blank");
        return clean;
    }

    /** Re-index in this transaction; drop cached detail once the change is visible. */
    private void changed(Listing l) {
        outbox.enqueue(l.getId());
        long id = l.getId();
        afterCommit(() -> {
            var detail = caches.getCache(ListingQueryService.DETAIL_CACHE);
            if (detail != null) detail.evict(id);
            var similar = caches.getCache(ListingQueryService.SIMILAR_CACHE);
            if (similar != null) similar.clear();
        });
    }

    private static void afterCommit(Runnable r) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) { r.run(); return; }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { r.run(); }
        });
    }

    private static void onRollback(Runnable r) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) { if (status != STATUS_COMMITTED) r.run(); }
        });
    }
}
