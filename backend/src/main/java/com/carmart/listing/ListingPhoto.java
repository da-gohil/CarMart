package com.carmart.listing;

import jakarta.persistence.*;

@Entity
@Table(name = "listing_photos")
public class ListingPhoto {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "listing_id")
    private Listing listing;
    @Column(nullable = false) private short position;
    @Column(name = "thumb_key", nullable = false) private String thumbKey;
    @Column(name = "large_key", nullable = false) private String largeKey;

    protected ListingPhoto() {}

    ListingPhoto(Listing listing, short position, String thumbKey, String largeKey) {
        this.listing = listing;
        this.position = position;
        this.thumbKey = thumbKey;
        this.largeKey = largeKey;
    }

    public Long getId() { return id; }
    public short getPosition() { return position; }
    void setPosition(short position) { this.position = position; }
    public String getThumbKey() { return thumbKey; }
    public String getLargeKey() { return largeKey; }
}
