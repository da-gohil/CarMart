package com.carmart.listing;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ListingTest {
    @Test
    void approvalSetsPublishedAtOnce() {
        var l = new Listing("1cm00000000000001", ListingStatus.PENDING, null);
        assertThat(l.getVin()).isEqualTo("1CM00000000000001");
        assertThat(l.getPublishedAt()).isNull();
        l.transitionTo(ListingStatus.PUBLISHED);
        var first = l.getPublishedAt();
        assertThat(first).isNotNull();
        l.transitionTo(ListingStatus.RESERVED);
        l.transitionTo(ListingStatus.PUBLISHED);
        assertThat(l.getPublishedAt()).isEqualTo(first);
    }

    @Test
    void rejectKeepsReasonUntilResubmitted() {
        var l = new Listing("1CM00000000000002", ListingStatus.PENDING, null);
        l.reject("Photos are blurry");
        assertThat(l.getRejectionReason()).isEqualTo("Photos are blurry");
        l.transitionTo(ListingStatus.PENDING);
        assertThat(l.getRejectionReason()).isNull();
    }

    @Test
    void illegalMovesAre409() {
        var sold = new Listing("1CM00000000000003", ListingStatus.PUBLISHED, null);
        sold.transitionTo(ListingStatus.SOLD);
        assertThatThrownBy(() -> sold.transitionTo(ListingStatus.PUBLISHED))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
        var pending = new Listing("1CM00000000000004", ListingStatus.PENDING, null);
        assertThatThrownBy(() -> pending.transitionTo(ListingStatus.SOLD)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void titleOmitsBlankTrim() {
        var l = new Listing("1CM00000000000005", ListingStatus.PENDING, null);
        l.setYear((short) 2021);
        l.setMake("Mazda");
        l.setModel("MX-5 Miata");
        assertThat(l.title()).isEqualTo("2021 Mazda MX-5 Miata");
        l.setTrimLevel("Club");
        assertThat(l.title()).isEqualTo("2021 Mazda MX-5 Miata Club");
    }
}
