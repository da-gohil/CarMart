package com.carmart.inquiry;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static com.carmart.inquiry.InquiryStatus.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InquiryTest {
    private static Inquiry inquiry() { return new Inquiry(null, null, "Pat", "pat@example.com", null, "Hi"); }

    @Test
    void replyMovesNewToContactedOnly() {
        var i = inquiry();
        i.replied();
        assertThat(i.getStatus()).isEqualTo(CONTACTED);
        i.changeStatus(CLOSED, false);
        i.replied();
        assertThat(i.getStatus()).isEqualTo(CLOSED);
    }

    @Test
    void soldOnlyThroughMarkSoldAndIsFinal() {
        var i = inquiry();
        assertThatThrownBy(() -> i.changeStatus(SOLD, true)).isInstanceOf(ResponseStatusException.class);
        i.markSold();
        assertThat(i.getStatus()).isEqualTo(SOLD);
        assertThatThrownBy(() -> i.changeStatus(CLOSED, true)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(i::markSold).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> i.assign(null)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void onlyAdminCanReopenClosed() {
        var i = inquiry();
        i.changeStatus(CLOSED, false);
        assertThatThrownBy(() -> i.changeStatus(CONTACTED, false)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(i::markSold).isInstanceOf(ResponseStatusException.class);
        i.changeStatus(CONTACTED, true);
        assertThat(i.getStatus()).isEqualTo(CONTACTED);
    }

    @Test
    void cannotMoveBackToNew() {
        var i = inquiry();
        i.changeStatus(CONTACTED, false);
        assertThatThrownBy(() -> i.changeStatus(NEW, true)).isInstanceOf(ResponseStatusException.class);
    }
}
