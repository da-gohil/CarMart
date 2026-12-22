package com.carmart.listing;

import com.carmart.IntegrationTest;
import com.carmart.admin.StaffBrowser;
import com.carmart.search.SearchIndexer;
import com.carmart.user.Role;
import com.carmart.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("unchecked")
class StaffListingIT extends IntegrationTest {
    private static final Random RANDOM = new Random();

    @Autowired TestRestTemplate http;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired SearchIndexer indexer;
    @Value("${app.storage.endpoint}") String storageEndpoint;
    @Value("${app.storage.bucket}") String bucket;

    StaffBrowser agent, admin;
    String make;

    @BeforeEach
    void setUp() throws Exception {
        indexer.ensureIndex();
        agent = StaffBrowser.signedIn(http, users, encoder, Role.AGENT);
        admin = StaffBrowser.signedIn(http, users, encoder, Role.ADMIN);
        make = "Mk" + Long.toString(Math.abs(RANDOM.nextLong()), 36);
    }

    @Test
    void agentListingIsModeratedBeforeItIsSearchable() throws Exception {
        var created = agent.call(HttpMethod.POST, "/api/staff/listings", form(null));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        long id = id(created.getBody());
        assertThat(listing(created.getBody())).containsEntry("status", "PENDING");
        assertThat(searchCount()).isZero();
        assertThat(http.getForEntity("/api/listings/" + id, Map.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        int reviewed = (Integer) created.getBody().get("version");
        // Approving a version the admin didn't see is refused.
        assertThat(admin.call(HttpMethod.POST, "/api/admin/listings/" + id + "/approve", Map.of("version", reviewed + 1))
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        var approved = admin.call(HttpMethod.POST, "/api/admin/listings/" + id + "/approve", Map.of("version", reviewed));
        assertThat(listing(approved.getBody())).containsEntry("status", "PUBLISHED");
        assertThat(searchCount()).isEqualTo(1);

        // An agent's edit of a published listing goes back to moderation and leaves search.
        var edit = form((Integer) approved.getBody().get("version"));
        edit.put("price", 19999);
        var edited = agent.call(HttpMethod.PUT, "/api/staff/listings/" + id, edit);
        assertThat(edited.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(listing(edited.getBody())).containsEntry("status", "PENDING").containsEntry("price", 19999);
        assertThat(searchCount()).isZero();

        // The old version is now stale.
        assertThat(agent.call(HttpMethod.PUT, "/api/staff/listings/" + id, edit).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        var mine = agent.call(HttpMethod.GET, "/api/staff/listings?status=PENDING", null).getBody();
        assertThat((List<Map<String, Object>>) mine.get("content")).extracting(r -> ((Number) r.get("id")).longValue()).contains(id);
        var queue = admin.call(HttpMethod.GET, "/api/admin/listings?status=PENDING&size=50", null);
        assertThat(queue.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(agent.call(HttpMethod.GET, "/api/admin/listings", null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        // Unfiltered staff table (both optional filters null) works for admins.
        assertThat(admin.call(HttpMethod.GET, "/api/staff/listings", null).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void agentPhotoOnPublishedListingIsReModeratedAndReservedCarsAreLocked() throws Exception {
        var created = agent.call(HttpMethod.POST, "/api/staff/listings", form(null));
        long id = id(created.getBody());
        var approved = admin.call(HttpMethod.POST, "/api/admin/listings/" + id + "/approve",
                Map.of("version", created.getBody().get("version")));
        assertThat(listing(approved.getBody())).containsEntry("status", "PUBLISHED");

        var res = agent.exchange(HttpMethod.POST, "/api/staff/listings/" + id + "/photos", multipart(png(), "car.png"),
                MediaType.MULTIPART_FORM_DATA, Map.class);
        assertThat(listing(res.getBody())).containsEntry("status", "PENDING");

        var again = admin.call(HttpMethod.POST, "/api/admin/listings/" + id + "/approve", Map.of("version", res.getBody().get("version")));
        admin.call(HttpMethod.POST, "/api/admin/listings/" + id + "/status", Map.of("status", "RESERVED"));
        var edit = form(((Integer) again.getBody().get("version")) + 1);
        assertThat(agent.call(HttpMethod.PUT, "/api/staff/listings/" + id, edit).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void adminListingsArePublishedAndDuplicateVinIsRejected() {
        var f = form(null);
        var created = admin.call(HttpMethod.POST, "/api/staff/listings", f);
        assertThat(listing(created.getBody())).containsEntry("status", "PUBLISHED");
        assertThat(admin.call(HttpMethod.POST, "/api/staff/listings", f).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        var bad = form(null);
        bad.put("vin", "IIIIIIIIIIIIIIIII");
        bad.put("state", "ZZ");
        var res = agent.call(HttpMethod.POST, "/api/staff/listings", bad);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((Map<String, Object>) res.getBody().get("errors")).containsKeys("vin", "stateValid");
    }

    @Test
    void agentCannotTouchAnotherAgentsListing() {
        long id = id(agent.call(HttpMethod.POST, "/api/staff/listings", form(null)).getBody());
        var other = StaffBrowser.signedIn(http, users, encoder, Role.AGENT);
        assertThat(other.call(HttpMethod.PUT, "/api/staff/listings/" + id, form(0)).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(other.call(HttpMethod.GET, "/api/staff/listings/" + id, null).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void photosAreStoredAndDeleted() throws Exception {
        long id = id(agent.call(HttpMethod.POST, "/api/staff/listings", form(null)).getBody());

        var res = agent.exchange(HttpMethod.POST, "/api/staff/listings/" + id + "/photos", multipart(png(), "car.png"),
                MediaType.MULTIPART_FORM_DATA, Map.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        var photos = (List<Map<String, Object>>) listing(res.getBody()).get("photos");
        assertThat(photos).hasSize(1);
        String thumb = (String) photos.getFirst().get("thumb");
        assertThat(thumb).startsWith("/media/listings/" + id + "/").endsWith("-thumb.jpg");
        assertThat(objectStatus(thumb)).isEqualTo(200);
        assertThat(objectStatus((String) photos.getFirst().get("large"))).isEqualTo(200);

        var notImage = agent.exchange(HttpMethod.POST, "/api/staff/listings/" + id + "/photos",
                multipart("just text, not an image".getBytes(), "x.png"), MediaType.MULTIPART_FORM_DATA, Map.class);
        assertThat(notImage.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);

        var deleted = agent.call(HttpMethod.DELETE, "/api/staff/listings/" + id + "/photos/" + photos.getFirst().get("id"), null);
        assertThat((List<?>) listing(deleted.getBody()).get("photos")).isEmpty();
        assertThat(objectStatus(thumb)).isEqualTo(404);
    }

    @Test
    void rejectNeedsAReason() {
        long id = id(agent.call(HttpMethod.POST, "/api/staff/listings", form(null)).getBody());
        assertThat(admin.call(HttpMethod.POST, "/api/admin/listings/" + id + "/reject", Map.of("reason", " "))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        var rejected = admin.call(HttpMethod.POST, "/api/admin/listings/" + id + "/reject", Map.of("reason", "Blurry photos"));
        assertThat(rejected.getBody()).containsEntry("rejectionReason", "Blurry photos");
        assertThat(listing(rejected.getBody())).containsEntry("status", "REJECTED");
        // Illegal moves are conflicts.
        assertThat(admin.call(HttpMethod.POST, "/api/admin/listings/" + id + "/status", Map.of("status", "RESERVED"))
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    private long searchCount() throws Exception {
        indexer.drain();
        return ((Number) http.getForObject("/api/listings?make=" + make, Map.class).get("totalElements")).longValue();
    }

    private int objectStatus(String publicUrl) {
        String key = publicUrl.substring("/media/".length());
        return RestClient.create().get().uri(storageEndpoint + "/" + bucket + "/" + key)
                .exchange((req, res) -> res.getStatusCode().value());
    }

    private Map<String, Object> form(Integer version) {
        var f = new HashMap<String, Object>();
        f.put("version", version);
        f.put("vin", vin());
        f.put("make", make);
        f.put("model", "Roadster");
        f.put("bodyType", "COUPE");
        f.put("fuel", "GASOLINE");
        f.put("transmission", "MANUAL");
        f.put("drivetrain", "RWD");
        f.put("year", 2021);
        f.put("mileage", 12000);
        f.put("price", 31000);
        f.put("condition", "USED");
        f.put("state", "ma");
        f.put("city", "Boston");
        f.put("features", List.of("Bluetooth"));
        return f;
    }

    private String vinCache;

    /** One VIN per test, so edits keep the same one. */
    private String vin() {
        if (vinCache == null) {
            String chars = "ABCDEFGHJKLMNPRSTUVWXYZ0123456789";
            var sb = new StringBuilder();
            for (int i = 0; i < 17; i++) sb.append(chars.charAt(RANDOM.nextInt(chars.length())));
            vinCache = sb.toString();
        }
        return vinCache;
    }

    private static LinkedMultiValueMap<String, Object> multipart(byte[] bytes, String filename) {
        var body = new LinkedMultiValueMap<String, Object>();
        body.add("file", new ByteArrayResource(bytes) {
            @Override public String getFilename() { return filename; }
        });
        return body;
    }

    private static byte[] png() throws Exception {
        var img = new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB);
        var out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private static long id(Map<String, Object> view) { return ((Number) listing(view).get("id")).longValue(); }

    private static Map<String, Object> listing(Map<String, Object> view) { return (Map<String, Object>) view.get("listing"); }
}
