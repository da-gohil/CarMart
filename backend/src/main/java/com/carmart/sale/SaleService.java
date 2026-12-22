package com.carmart.sale;

import com.carmart.auth.AppUserDetails;
import com.carmart.common.PageResponse;
import com.carmart.inquiry.InquiryRepository;
import com.carmart.inquiry.InquiryService;
import com.carmart.inquiry.InquiryStatus;
import com.carmart.listing.ListingQueryService;
import com.carmart.listing.ListingStatus;
import com.carmart.search.SearchOutbox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.EnumSet;

@Service
public class SaleService {
    private static final Logger log = LoggerFactory.getLogger(SaleService.class);

    private final SaleRepository sales;
    private final InquiryService inquiryService;
    private final InquiryRepository inquiries;
    private final SearchOutbox outbox;
    private final CacheManager caches;
    private final JdbcTemplate jdbc;

    public SaleService(SaleRepository sales, InquiryService inquiryService, InquiryRepository inquiries,
                       SearchOutbox outbox, CacheManager caches, JdbcTemplate jdbc) {
        this.sales = sales;
        this.inquiryService = inquiryService;
        this.inquiries = inquiries;
        this.outbox = outbox;
        this.caches = caches;
        this.jdbc = jdbc;
    }

    /** Closes the deal: sale + commission, inquiry SOLD, listing SOLD, competing inquiries CLOSED, all in one transaction. */
    @Transactional
    public SaleDtos.Item sell(long inquiryId, int salePrice, AppUserDetails me) {
        var inquiry = inquiryService.findWorkable(inquiryId, me);
        if (inquiry.getAgent() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assign this inquiry to an agent before selling");
        }
        var listing = inquiry.getListing();
        if (sales.existsByListingId(listing.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This car has already been sold");
        }
        inquiry.markSold();
        listing.transitionTo(ListingStatus.SOLD);
        var sale = sales.save(new Sale(listing, inquiry, inquiry.getAgent(), salePrice));
        inquiries.closeOthers(listing.getId(), inquiryId, InquiryStatus.CLOSED,
                EnumSet.of(InquiryStatus.NEW, InquiryStatus.CONTACTED), Instant.now());
        outbox.enqueue(listing.getId());
        evictAfterCommit(listing.getId());
        return SaleDtos.Item.of(sale);
    }

    @Transactional(readOnly = true)
    public SaleDtos.Mine mine(long agentId, int page, int size) {
        var result = sales.findByAgentId(agentId, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "soldAt")));
        var totals = jdbc.queryForObject("""
                SELECT count(*), coalesce(sum(sale_price), 0), coalesce(sum(commission_amount), 0)
                FROM sales WHERE agent_id = ?""",
                (rs, n) -> new SaleDtos.Totals(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3)), agentId);
        return new SaleDtos.Mine(PageResponse.of(result, SaleDtos.Item::of), totals);
    }

    /** After commit, so a concurrent reader can't re-cache the pre-sale detail. A cache outage only leaves it stale for its TTL. */
    private void evictAfterCommit(long listingId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    Cache detail = caches.getCache(ListingQueryService.DETAIL_CACHE);
                    if (detail != null) detail.evict(listingId);
                    Cache similar = caches.getCache(ListingQueryService.SIMILAR_CACHE);
                    if (similar != null) similar.clear();
                } catch (RuntimeException e) {
                    log.warn("Cache eviction failed for listing {}: {}", listingId, e.getMessage());
                }
            }
        });
    }
}
