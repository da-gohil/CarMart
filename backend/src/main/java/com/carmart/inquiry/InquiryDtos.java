package com.carmart.inquiry;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class InquiryDtos {
    private InquiryDtos() {}

    public record CreateRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @Pattern(regexp = "^[+0-9 ().-]{7,30}$", message = "must be a valid phone number") String phone,
            @NotBlank @Size(max = 2000) String message) {}

    public record Created(long id, InquiryStatus status, Instant createdAt) {}

    public record ReplyRequest(@NotBlank @Size(max = 2000) String body) {}

    public record StatusRequest(@NotNull InquiryStatus status) {}

    public record AssignRequest(@NotNull Long agentId) {}

    public record Reply(String authorName, String body, Instant createdAt) {
        static Reply of(InquiryReply r) { return new Reply(r.getAuthor().getFullName(), r.getBody(), r.getCreatedAt()); }
    }

    /** The customer's own view (account page). */
    public record Mine(long id, long listingId, String listingTitle, String message, InquiryStatus status,
                       Instant createdAt, List<Reply> replies) {}

    /** A row in the staff queue. */
    public record QueueItem(long id, long listingId, String listingTitle, Integer listingPrice,
                            String customerName, String customerEmail, String customerPhone,
                            InquiryStatus status, Long agentId, String agentName, Instant createdAt) {
        static QueueItem of(Inquiry i) {
            var l = i.getListing();
            var a = i.getAgent();
            return new QueueItem(i.getId(), l.getId(), l.title(), l.getPrice(), i.getName(), i.getEmail(), i.getPhone(),
                    i.getStatus(), a == null ? null : a.getId(), a == null ? null : a.getFullName(), i.getCreatedAt());
        }
    }

    /** {@code agentCommissionRate} lets the UI preview the commission before selling. */
    public record Detail(QueueItem summary, String listingStatus, String message, BigDecimal agentCommissionRate,
                         List<Reply> replies) {}

    public record Agent(long id, String fullName) {}
}
