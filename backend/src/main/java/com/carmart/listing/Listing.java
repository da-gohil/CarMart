package com.carmart.listing;

import com.carmart.user.User;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Entity
@Table(name = "listings")
public class Listing {

    /** Allowed status moves. Anything else is a 409. */
    private static final Map<ListingStatus, Set<ListingStatus>> TRANSITIONS = Map.of(
            ListingStatus.PENDING, EnumSet.of(ListingStatus.PUBLISHED, ListingStatus.REJECTED, ListingStatus.REMOVED),
            ListingStatus.PUBLISHED, EnumSet.of(ListingStatus.RESERVED, ListingStatus.SOLD, ListingStatus.REMOVED, ListingStatus.PENDING),
            ListingStatus.RESERVED, EnumSet.of(ListingStatus.PUBLISHED, ListingStatus.SOLD, ListingStatus.REMOVED, ListingStatus.PENDING),
            ListingStatus.REJECTED, EnumSet.of(ListingStatus.PENDING, ListingStatus.REMOVED),
            ListingStatus.SOLD, EnumSet.of(ListingStatus.REMOVED),
            ListingStatus.REMOVED, EnumSet.noneOf(ListingStatus.class));

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 17)
    private String vin;
    @Column(nullable = false) private String make;
    @Column(nullable = false) private String model;
    @Column(name = "trim") private String trimLevel;
    @Enumerated(EnumType.STRING) @Column(name = "body_type", nullable = false) private BodyType bodyType;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Fuel fuel;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Transmission transmission;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Drivetrain drivetrain;
    @Column(nullable = false) private short year;
    @Column(nullable = false) private int mileage;
    private Integer price;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Condition condition;
    @Column(name = "exterior_color") private String exteriorColor;
    @Column(name = "interior_color") private String interiorColor;
    private String engine;
    private Short horsepower;
    @Column(name = "mpg_city") private Short mpgCity;
    @Column(name = "mpg_hwy") private Short mpgHwy;
    private Short seats;
    private Short owners;
    @Column(name = "accident_free") private Boolean accidentFree;
    @Column(nullable = false, length = 2) private String state;
    @Column(nullable = false) private String city;
    private String description;
    @JdbcTypeCode(SqlTypes.ARRAY) @Column(nullable = false, columnDefinition = "text[]")
    private List<String> features = new ArrayList<>();
    @Enumerated(EnumType.STRING) @Column(nullable = false) private ListingStatus status;
    @Column(name = "rejection_reason") private String rejectionReason;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "created_by") private User createdBy;
    @Column(name = "published_at") private Instant publishedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false) private Instant updatedAt = Instant.now();
    @Version private int version;

    @OneToMany(mappedBy = "listing", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<ListingPhoto> photos = new ArrayList<>();

    protected Listing() {}

    public Listing(String vin, ListingStatus status, User createdBy) {
        this.vin = vin.toUpperCase();
        this.status = status;
        this.createdBy = createdBy;
        if (status == ListingStatus.PUBLISHED) publishedAt = Instant.now();
    }

    public void transitionTo(ListingStatus next) {
        if (next == status) return;
        if (!TRANSITIONS.get(status).contains(next)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot move a " + status + " listing to " + next);
        }
        if (next == ListingStatus.PUBLISHED && publishedAt == null) publishedAt = Instant.now();
        if (next != ListingStatus.REJECTED) rejectionReason = null;
        status = next;
        touch();
    }

    public void reject(String reason) {
        transitionTo(ListingStatus.REJECTED);
        rejectionReason = reason;
    }

    public void touch() { updatedAt = Instant.now(); }

    public String title() {
        return year + " " + make + " " + model + (trimLevel == null || trimLevel.isBlank() ? "" : " " + trimLevel);
    }

    public void addPhoto(String thumbKey, String largeKey) {
        photos.add(new ListingPhoto(this, (short) photos.size(), thumbKey, largeKey));
    }

    // --- getters / setters
    public Long getId() { return id; }
    public String getVin() { return vin; }
    public String getMake() { return make; }
    public void setMake(String make) { this.make = make; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getTrimLevel() { return trimLevel; }
    public void setTrimLevel(String trimLevel) { this.trimLevel = trimLevel; }
    public BodyType getBodyType() { return bodyType; }
    public void setBodyType(BodyType bodyType) { this.bodyType = bodyType; }
    public Fuel getFuel() { return fuel; }
    public void setFuel(Fuel fuel) { this.fuel = fuel; }
    public Transmission getTransmission() { return transmission; }
    public void setTransmission(Transmission transmission) { this.transmission = transmission; }
    public Drivetrain getDrivetrain() { return drivetrain; }
    public void setDrivetrain(Drivetrain drivetrain) { this.drivetrain = drivetrain; }
    public short getYear() { return year; }
    public void setYear(short year) { this.year = year; }
    public int getMileage() { return mileage; }
    public void setMileage(int mileage) { this.mileage = mileage; }
    public Integer getPrice() { return price; }
    public void setPrice(Integer price) { this.price = price; }
    public Condition getCondition() { return condition; }
    public void setCondition(Condition condition) { this.condition = condition; }
    public String getExteriorColor() { return exteriorColor; }
    public void setExteriorColor(String exteriorColor) { this.exteriorColor = exteriorColor; }
    public String getInteriorColor() { return interiorColor; }
    public void setInteriorColor(String interiorColor) { this.interiorColor = interiorColor; }
    public String getEngine() { return engine; }
    public void setEngine(String engine) { this.engine = engine; }
    public Short getHorsepower() { return horsepower; }
    public void setHorsepower(Short horsepower) { this.horsepower = horsepower; }
    public Short getMpgCity() { return mpgCity; }
    public void setMpgCity(Short mpgCity) { this.mpgCity = mpgCity; }
    public Short getMpgHwy() { return mpgHwy; }
    public void setMpgHwy(Short mpgHwy) { this.mpgHwy = mpgHwy; }
    public Short getSeats() { return seats; }
    public void setSeats(Short seats) { this.seats = seats; }
    public Short getOwners() { return owners; }
    public void setOwners(Short owners) { this.owners = owners; }
    public Boolean getAccidentFree() { return accidentFree; }
    public void setAccidentFree(Boolean accidentFree) { this.accidentFree = accidentFree; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public List<String> getFeatures() { return features; }
    public void setFeatures(List<String> features) { this.features = new ArrayList<>(features); }
    public ListingStatus getStatus() { return status; }
    public String getRejectionReason() { return rejectionReason; }
    public User getCreatedBy() { return createdBy; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public int getVersion() { return version; }
    public List<ListingPhoto> getPhotos() { return photos; }
}
