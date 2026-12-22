package com.carmart.inquiry;

import com.carmart.IntegrationTest;
import com.carmart.TestBrowser;
import com.carmart.TestData;
import com.carmart.listing.BodyType;
import com.carmart.listing.Fuel;
import com.carmart.listing.ListingStatus;
import com.carmart.search.SearchIndexer;
import com.carmart.user.Role;
import com.carmart.user.User;
import com.carmart.user.UserRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Inquiry → claim → reply → sell → commission, through the HTTP API with real sessions. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestPropertySource(properties = "management.health.mail.enabled=false") // the mocked sender has no SMTP to check
class InquiryFlowIT extends IntegrationTest {
    private static final String PASSWORD = "test-password-1";

    @Autowired TestRestTemplate http;
    @Autowired TestData data;
    @Autowired SearchIndexer indexer;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired StringRedisTemplate redis;
    @MockitoBean JavaMailSender mail;

    String admin, agent, agent2, customer;

    @BeforeAll
    void users() throws Exception {
        indexer.ensureIndex();
        admin = user(Role.ADMIN, null);
        agent = user(Role.AGENT, new BigDecimal("0.0250"));
        agent2 = user(Role.AGENT, new BigDecimal("0.0200"));
        customer = user(Role.CUSTOMER, null);
    }

    @BeforeEach
    void resetRateLimit() {
        var keys = redis.keys("carmart:rl:inquiry:*");
        if (!keys.isEmpty()) redis.delete(keys);
    }

    private String user(Role role, BigDecimal rate) {
        var u = new User(role.name().toLowerCase() + "-" + UUID.randomUUID() + "@example.com", encoder.encode(PASSWORD),
                "Test " + role.name().toLowerCase(), null, role);
        u.setCommissionRate(rate);
        return users.save(u).getEmail();
    }

    private TestBrowser as(String email) { return TestBrowser.login(http, email, PASSWORD); }

    private long publishedListing(int price) {
        return data.listing("Inqmake", "Model" + UUID.randomUUID().toString().substring(0, 6), BodyType.SEDAN,
                Fuel.GASOLINE, price, ListingStatus.PUBLISHED).getId();
    }

    private long inquire(TestBrowser b, long listingId) {
        var res = b.post("/api/listings/" + listingId + "/inquiries",
                Map.of("name", "<b>Pat</b> Buyer", "email", "Pat@Example.com", "phone", "+1 617 555 0100", "message", "Is it available?"));
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res.getBody()).containsEntry("status", "NEW");
        return ((Number) res.getBody().get("id")).longValue();
    }

    @Test
    void guestInquiryIsCreatedAndEmailed() {
        long id = inquire(new TestBrowser(http), publishedListing(20_000));

        var sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail, timeout(5000).times(2)).send(sent.capture());
        assertThat(sent.getAllValues()).extracting(m -> m.getTo()[0])
                .containsExactlyInAnyOrder("pat@example.com", "sales@carmart.local");
        assertThat(sent.getAllValues()).anySatisfy(m -> assertThat(m.getText()).contains("/staff/inquiries/" + id));
    }

    @Test
    void mailFailureDoesNotFailTheRequest() {
        doThrow(new org.springframework.mail.MailSendException("SMTP down")).when(mail).send(any(SimpleMailMessage.class));
        inquire(new TestBrowser(http), publishedListing(20_000));
    }

    @Test
    void invalidInquiryIs400AndHiddenListingIs404() {
        var guest = new TestBrowser(http);
        long id = publishedListing(20_000);
        assertThat(guest.post("/api/listings/" + id + "/inquiries", Map.of("name", "P", "email", "nope", "message", "x"))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        long pending = data.listing("Inqmake", "Hidden", BodyType.SUV, Fuel.GASOLINE, 1000, ListingStatus.PENDING).getId();
        assertThat(guest.post("/api/listings/" + pending + "/inquiries",
                Map.of("name", "P", "email", "p@example.com", "message", "x")).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @SuppressWarnings("unchecked")
    void claimReplySellFlow() throws Exception {
        long listingId = publishedListing(30_000);
        indexer.drain();
        var cust = as(customer);
        long inquiryId = inquire(cust, listingId);
        long competing = inquire(new TestBrowser(http), listingId);

        var a1 = as(agent);
        var a2 = as(agent2);
        // Unassigned queue shows it; selling before anyone claims is refused.
        var queue = (List<Map<String, Object>>) a1.get("/api/staff/inquiries?scope=unassigned&size=50").getBody().get("content");
        assertThat(queue).extracting(m -> ((Number) m.get("id")).longValue()).contains(inquiryId);
        assertThat(as(admin).post("/api/staff/inquiries/" + inquiryId + "/sell", Map.of("salePrice", 29_000))
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Admins hand inquiries out via assign; they don't claim (commission is for agents).
        assertThat(as(admin).post("/api/staff/inquiries/" + inquiryId + "/claim", null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        // First claim wins, the second is a conflict; the loser can no longer see or work it.
        assertThat(a1.post("/api/staff/inquiries/" + inquiryId + "/claim", null).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(a2.post("/api/staff/inquiries/" + inquiryId + "/claim", null).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(a2.get("/api/staff/inquiries/" + inquiryId).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(a2.post("/api/staff/inquiries/" + inquiryId + "/replies", Map.of("body", "Hi"))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Reply → CONTACTED, customer emailed, visible in their account.
        clearInvocations(mail);
        var replied = a1.post("/api/staff/inquiries/" + inquiryId + "/replies", Map.of("body", "Yes, come test drive it!"));
        assertThat(((Map<String, Object>) replied.getBody().get("summary")).get("status")).isEqualTo("CONTACTED");
        verify(mail, timeout(5000)).send(any(SimpleMailMessage.class));
        var mine = (List<Map<String, Object>>) cust.get("/api/me/inquiries").getBody().get("content");
        assertThat(mine).hasSize(1);
        assertThat((List<Map<String, Object>>) mine.get(0).get("replies"))
                .singleElement().satisfies(r -> assertThat(r).containsEntry("body", "Yes, come test drive it!"));

        // Sell: 29,999 × 2.5% = 749.975 → 749.98
        var sold = a1.post("/api/staff/inquiries/" + inquiryId + "/sell", Map.of("salePrice", 29_999));
        assertThat(sold.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(new BigDecimal(sold.getBody().get("commissionAmount").toString())).isEqualByComparingTo("749.98");
        assertThat(a1.post("/api/staff/inquiries/" + inquiryId + "/sell", Map.of("salePrice", 29_999))
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        var detail = (Map<String, Object>) as(admin).get("/api/staff/inquiries/" + competing).getBody().get("summary");
        assertThat(detail).containsEntry("status", "CLOSED");
        // A closed, unassigned inquiry can't be claimed.
        assertThat(a2.post("/api/staff/inquiries/" + competing + "/claim", null).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(http.getForObject("/api/listings/" + listingId, Map.class)).containsEntry("status", "SOLD");
        indexer.drain();
        var results = (List<Map<String, Object>>) http.getForObject("/api/listings?make=Inqmake&size=50", Map.class).get("content");
        assertThat(results).extracting(m -> ((Number) m.get("id")).longValue()).doesNotContain(listingId);
        var guest = new TestBrowser(http);
        assertThat(guest.post("/api/listings/" + listingId + "/inquiries",
                Map.of("name", "P", "email", "p@example.com", "message", "Still there?")).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        var sales = a1.get("/api/staff/sales/mine").getBody();
        var totals = (Map<String, Object>) sales.get("totals");
        assertThat(totals).containsEntry("count", 1).containsEntry("revenue", 29_999);
        assertThat(new BigDecimal(totals.get("commission").toString())).isEqualByComparingTo("749.98");
    }

    @Test
    void agentsCannotSeeAllButAdminsCanReassignAndSeeStats() {
        long inquiryId = inquire(new TestBrowser(http), publishedListing(15_000));
        var a1 = as(agent);
        assertThat(a1.get("/api/staff/inquiries?scope=all").getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(a1.get("/api/admin/stats").getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        var adm = as(admin);
        assertThat(adm.get("/api/staff/inquiries?scope=all&status=NEW").getStatusCode()).isEqualTo(HttpStatus.OK);
        var agents = http.getForEntity("/api/staff/agents", String.class);
        assertThat(agents.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        long agentId = users.findByEmailIgnoreCase(agent).orElseThrow().getId();
        var assigned = adm.post("/api/admin/inquiries/" + inquiryId + "/assign", Map.of("agentId", agentId));
        assertThat(assigned.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(a1.get("/api/staff/inquiries/" + inquiryId).getStatusCode()).isEqualTo(HttpStatus.OK);
        long customerId = users.findByEmailIgnoreCase(customer).orElseThrow().getId();
        assertThat(adm.post("/api/admin/inquiries/" + inquiryId + "/assign", Map.of("agentId", customerId))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        var stats = adm.get("/api/admin/stats");
        assertThat(stats.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(stats.getBody()).containsKeys("listingsByStatus", "topMakes", "bodyTypes", "sales", "agents", "inquiriesByStatus");
        assertThat(((Map<?, ?>) stats.getBody().get("inquiriesByStatus")).get("NEW")).isNotNull();
    }
}
