package com.carmart.inquiry;

/** Published inside the transaction; mail goes out only after it commits (see {@link InquiryMailer}). */
public final class InquiryEvents {
    private InquiryEvents() {}

    public record Created(long inquiryId, String customerName, String customerEmail, String listingTitle, String message) {}

    public record Replied(long inquiryId, String customerName, String customerEmail, String listingTitle, String body) {}
}
