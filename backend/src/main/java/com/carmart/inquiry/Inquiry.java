package com.carmart.inquiry;

import com.carmart.listing.Listing;
import com.carmart.user.User;
import jakarta.persistence.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Entity
@Table(name = "inquiries")
public class Inquiry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "listing_id")
    private Listing listing;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "customer_id")
    private User customer;
    @Column(nullable = false) private String name;
    @Column(nullable = false) private String email;
    private String phone;
    @Column(nullable = false) private String message;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private InquiryStatus status = InquiryStatus.NEW;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "agent_id")
    private User agent;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false) private Instant updatedAt = Instant.now();

    protected Inquiry() {}

    public Inquiry(Listing listing, User customer, String name, String email, String phone, String message) {
        this.listing = listing;
        this.customer = customer;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.message = message;
    }

    /**
     * Manual status change from the staff UI. SOLD only happens through {@link #markSold()}; SOLD is final;
     * CLOSED is final too, except that an admin may reopen it as CONTACTED.
     */
    public void changeStatus(InquiryStatus next, boolean admin) {
        if (next == status) return;
        boolean ok = switch (status) {
            case NEW, CONTACTED -> next == InquiryStatus.CONTACTED || next == InquiryStatus.CLOSED;
            case CLOSED -> admin && next == InquiryStatus.CONTACTED;
            case SOLD -> false;
        };
        if (!ok) throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot move a " + status + " inquiry to " + next);
        set(next);
    }

    /** A staff reply means the customer has been contacted. */
    public void replied() {
        if (status == InquiryStatus.NEW) set(InquiryStatus.CONTACTED);
    }

    public void markSold() {
        if (status != InquiryStatus.NEW && status != InquiryStatus.CONTACTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only an open inquiry can be marked as sold");
        }
        set(InquiryStatus.SOLD);
    }

    public void assign(User agent) {
        if (status == InquiryStatus.SOLD) throw new ResponseStatusException(HttpStatus.CONFLICT, "A sold inquiry cannot be reassigned");
        this.agent = agent;
        updatedAt = Instant.now();
    }

    public boolean isAssignedTo(long userId) { return agent != null && agent.getId() == userId; }

    private void set(InquiryStatus next) {
        status = next;
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Listing getListing() { return listing; }
    public User getCustomer() { return customer; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getMessage() { return message; }
    public InquiryStatus getStatus() { return status; }
    public User getAgent() { return agent; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
