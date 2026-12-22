package com.carmart.inquiry;

import com.carmart.user.User;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "inquiry_replies")
public class InquiryReply {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "inquiry_id")
    private Inquiry inquiry;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "author_id")
    private User author;
    @Column(nullable = false) private String body;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt = Instant.now();

    protected InquiryReply() {}

    public InquiryReply(Inquiry inquiry, User author, String body) {
        this.inquiry = inquiry;
        this.author = author;
        this.body = body;
    }

    public Long getId() { return id; }
    public Inquiry getInquiry() { return inquiry; }
    public User getAuthor() { return author; }
    public String getBody() { return body; }
    public Instant getCreatedAt() { return createdAt; }
}
