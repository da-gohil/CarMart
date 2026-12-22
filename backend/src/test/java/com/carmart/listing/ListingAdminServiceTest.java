package com.carmart.listing;

import com.carmart.auth.AppUserDetails;
import com.carmart.media.ImageService;
import com.carmart.media.StorageService;
import com.carmart.search.SearchOutbox;
import com.carmart.user.Role;
import com.carmart.user.User;
import com.carmart.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class ListingAdminServiceTest {
    ListingRepository listings = mock(ListingRepository.class);
    SearchOutbox outbox = mock(SearchOutbox.class);
    ListingAdminService service = new ListingAdminService(listings, mock(UserRepository.class), outbox,
            mock(ImageService.class), mock(StorageService.class), new ConcurrentMapCacheManager());

    User agent = user(1L, Role.AGENT);
    AppUserDetails agentMe = AppUserDetails.of(agent);
    AppUserDetails otherAgent = AppUserDetails.of(user(2L, Role.AGENT));
    AppUserDetails admin = AppUserDetails.of(user(3L, Role.ADMIN));
    Listing listing;

    @BeforeEach
    void setUp() {
        listing = new Listing("1HGCM82633A004352", ListingStatus.PUBLISHED, agent);
        ReflectionTestUtils.setField(listing, "id", 10L);
        when(listings.findWithPhotos(10L)).thenReturn(Optional.of(listing));
        when(listings.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void agentEditOfOwnPublishedListingSendsItBackToModeration() {
        var view = service.update(10L, form(0, 25000), agentMe);
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.PENDING);
        assertThat(view.listing().price()).isEqualTo(25000);
        verify(outbox).enqueue(10L);
    }

    @Test
    void adminEditKeepsStatus() {
        service.update(10L, form(0, 25000), admin);
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.PUBLISHED);
    }

    @Test
    void agentCannotEditAnotherAgentsListing() {
        assertThatThrownBy(() -> service.update(10L, form(0, 25000), otherAgent))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(403));
        assertThatThrownBy(() -> service.get(10L, otherAgent)).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(outbox);
    }

    @Test
    void agentCannotEditSoldListingButAdminCan() {
        listing.transitionTo(ListingStatus.SOLD);
        assertThatThrownBy(() -> service.update(10L, form(listing.getVersion(), 1), agentMe))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(409));
        assertThat(service.editable(10L, admin)).isSameAs(listing);
    }

    @Test
    void staleVersionIsRejected() {
        assertThatThrownBy(() -> service.update(10L, form(5, 25000), agentMe)).isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.PUBLISHED);
    }

    @Test
    void freeTextIsSanitized() {
        var f = form(0, 1);
        f = new ListingForm(0, f.vin(), "<b>Honda</b>", "Accord", null, BodyType.SEDAN, Fuel.GASOLINE, Transmission.AUTOMATIC,
                Drivetrain.FWD, 2020, 1000, 1, Condition.USED, null, null, null, null, null, null, null, null, null, "ma",
                "Boston", "<script>x</script>Nice", List.of("A", " ", "A"));
        service.update(10L, f, admin);
        assertThat(listing.getMake()).isEqualTo("Honda");
        assertThat(listing.getDescription()).isEqualTo("Nice");
        assertThat(listing.getState()).isEqualTo("MA");
        assertThat(listing.getFeatures()).containsExactly("A");
    }

    static ListingForm form(int version, Integer price) {
        return new ListingForm(version, "1HGCM82633A004352", "Honda", "Accord", "EX", BodyType.SEDAN, Fuel.GASOLINE,
                Transmission.AUTOMATIC, Drivetrain.FWD, 2020, 30000, price, Condition.USED, "Blue", "Black", "2.0L I4",
                (short) 190, (short) 30, (short) 38, (short) 5, (short) 1, true, "MA", "Boston", "Clean", List.of("Bluetooth"));
    }

    static User user(long id, Role role) {
        var u = new User("u" + id + "@example.com", "x", "User " + id, null, role);
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }
}
