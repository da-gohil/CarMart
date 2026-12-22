package com.carmart.sale;

import com.carmart.inquiry.Inquiry;
import com.carmart.listing.Listing;
import com.carmart.user.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

@Entity
@Table(name = "sales")
public class Sale {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "listing_id")
    private Listing listing;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "inquiry_id")
    private Inquiry inquiry;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "agent_id")
    private User agent;
    @Column(name = "sale_price", nullable = false) private int salePrice;
    @Column(name = "commission_rate", nullable = false) private BigDecimal commissionRate;
    @Column(name = "commission_amount", nullable = false) private BigDecimal commissionAmount;
    @Column(name = "sold_at", nullable = false) private Instant soldAt = Instant.now();

    protected Sale() {}

    /** Records the agent's rate at the moment of sale, so later rate changes don't rewrite history. */
    public Sale(Listing listing, Inquiry inquiry, User agent, int salePrice) {
        this.listing = listing;
        this.inquiry = inquiry;
        this.agent = agent;
        this.salePrice = salePrice;
        this.commissionRate = agent.getCommissionRate() == null ? BigDecimal.ZERO : agent.getCommissionRate();
        this.commissionAmount = commission(salePrice, commissionRate);
    }

    /** price × rate, rounded half-up to cents. */
    public static BigDecimal commission(int salePrice, BigDecimal rate) {
        return BigDecimal.valueOf(salePrice).multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    public Long getId() { return id; }
    public Listing getListing() { return listing; }
    public Inquiry getInquiry() { return inquiry; }
    public User getAgent() { return agent; }
    public int getSalePrice() { return salePrice; }
    public BigDecimal getCommissionRate() { return commissionRate; }
    public BigDecimal getCommissionAmount() { return commissionAmount; }
    public Instant getSoldAt() { return soldAt; }
}
