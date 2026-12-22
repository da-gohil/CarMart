package com.carmart.sale;

import com.carmart.inquiry.Inquiry;
import com.carmart.user.Role;
import com.carmart.user.User;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class SaleTest {
    @Test
    void commissionRoundsHalfUpToCents() {
        assertThat(Sale.commission(48_500, new BigDecimal("0.0200"))).isEqualByComparingTo("970.00");
        assertThat(Sale.commission(12_345, new BigDecimal("0.0250"))).isEqualByComparingTo("308.63"); // 308.625
        assertThat(Sale.commission(10_001, new BigDecimal("0.0001"))).isEqualByComparingTo("1.00");  // 1.0001
        assertThat(Sale.commission(10_000_000, new BigDecimal("0.5000"))).isEqualByComparingTo("5000000.00");
        assertThat(Sale.commission(12_345, new BigDecimal("0.0250")).scale()).isEqualTo(2);
    }

    @Test
    void missingRateMeansZeroCommission() {
        var agent = new User("a@example.com", "x", "Agent", null, Role.AGENT);
        var sale = new Sale(null, new Inquiry(null, null, "P", "p@example.com", null, "Hi"), agent, 30_000);
        assertThat(sale.getCommissionRate()).isEqualByComparingTo("0");
        assertThat(sale.getCommissionAmount()).isEqualByComparingTo("0.00");
    }
}
