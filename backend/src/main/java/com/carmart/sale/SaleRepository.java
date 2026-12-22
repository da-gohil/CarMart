package com.carmart.sale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SaleRepository extends JpaRepository<Sale, Long> {
    boolean existsByListingId(Long listingId);

    @EntityGraph(attributePaths = "listing")
    Page<Sale> findByAgentId(Long agentId, Pageable pageable);
}
