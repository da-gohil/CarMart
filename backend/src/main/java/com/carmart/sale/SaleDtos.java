package com.carmart.sale;

import com.carmart.common.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;

public final class SaleDtos {
    private SaleDtos() {}

    public record SellRequest(@NotNull @Positive @Max(10_000_000) Integer salePrice) {}

    public record Item(long id, long inquiryId, long listingId, String listingTitle, int salePrice,
                       BigDecimal commissionRate, BigDecimal commissionAmount, Instant soldAt) {
        static Item of(Sale s) {
            return new Item(s.getId(), s.getInquiry().getId(), s.getListing().getId(), s.getListing().title(),
                    s.getSalePrice(), s.getCommissionRate(), s.getCommissionAmount(), s.getSoldAt());
        }
    }

    public record Totals(long count, long revenue, BigDecimal commission) {}

    public record Mine(PageResponse<Item> sales, Totals totals) {}
}
