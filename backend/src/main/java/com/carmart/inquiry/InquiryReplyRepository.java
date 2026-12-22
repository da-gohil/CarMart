package com.carmart.inquiry;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface InquiryReplyRepository extends JpaRepository<InquiryReply, Long> {
    @EntityGraph(attributePaths = "author")
    List<InquiryReply> findByInquiryIdInOrderByCreatedAtAsc(Collection<Long> inquiryIds);
}
