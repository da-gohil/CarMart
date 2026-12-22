package com.carmart.listing;

public enum ListingStatus {
    PENDING, PUBLISHED, RESERVED, SOLD, REJECTED, REMOVED;

    /** Shown in browse/search results. */
    public boolean searchable() { return this == PUBLISHED || this == RESERVED; }

    /** Detail page reachable by anyone (sold cars keep their URL so shared links and dream lists don't break). */
    public boolean publiclyVisible() { return searchable() || this == SOLD; }
}
