package com.carmart.inquiry;

import com.carmart.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;

public interface InquiryRepository extends JpaRepository<Inquiry, Long> {

    @EntityGraph(attributePaths = {"listing", "agent"})
    Page<Inquiry> findByCustomerId(Long customerId, Pageable pageable);

    /** Staff queue. {@code agentId} null = any agent; {@code unassigned} restricts to the shared queue. */
    @EntityGraph(attributePaths = {"listing", "agent"})
    @Query(value = """
            select i from Inquiry i left join i.agent a
            where (:status is null or i.status = :status)
              and (:unassigned = false or a is null)
              and (:agentId is null or a.id = :agentId)""",
            countQuery = """
            select count(i) from Inquiry i left join i.agent a
            where (:status is null or i.status = :status)
              and (:unassigned = false or a is null)
              and (:agentId is null or a.id = :agentId)""")
    Page<Inquiry> queue(InquiryStatus status, boolean unassigned, Long agentId, Pageable pageable);

    /** Conditional update so two agents can never both claim the same inquiry. */
    @Modifying(clearAutomatically = true)
    @Query("update Inquiry i set i.agent = :agent, i.updatedAt = :now where i.id = :id and i.agent is null"
            + " and i.status in (com.carmart.inquiry.InquiryStatus.NEW, com.carmart.inquiry.InquiryStatus.CONTACTED)")
    int claim(long id, User agent, Instant now);

    @Modifying(flushAutomatically = true)
    @Query("""
            update Inquiry i set i.status = :closed, i.updatedAt = :now
            where i.listing.id = :listingId and i.id <> :keepId and i.status in :open""")
    int closeOthers(long listingId, long keepId, InquiryStatus closed, Collection<InquiryStatus> open, Instant now);
}
