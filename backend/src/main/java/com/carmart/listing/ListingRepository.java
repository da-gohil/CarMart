package com.carmart.listing;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ListingRepository extends JpaRepository<Listing, Long> {

    @EntityGraph(attributePaths = "photos")
    @Query("select l from Listing l where l.id = :id")
    Optional<Listing> findWithPhotos(Long id);

    @EntityGraph(attributePaths = "photos")
    @Query("select distinct l from Listing l where l.id in :ids")
    List<Listing> findAllWithPhotos(Collection<Long> ids);

    boolean existsByVin(String vin);

    Page<Listing> findByStatus(ListingStatus status, Pageable pageable);

    Page<Listing> findByCreatedById(Long userId, Pageable pageable);

    /** Staff tables: both filters optional. */
    @Query("select l from Listing l where (:status is null or l.status = :status) and (:userId is null or l.createdBy.id = :userId)")
    Page<Listing> findForStaff(ListingStatus status, Long userId, Pageable pageable);
}
