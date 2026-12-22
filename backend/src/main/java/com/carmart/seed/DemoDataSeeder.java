package com.carmart.seed;

import com.carmart.config.AppProperties;
import com.carmart.listing.*;
import com.carmart.media.ImageService;
import com.carmart.media.PlaceholderImages;
import com.carmart.media.StorageService;
import com.carmart.search.SearchOutbox;
import com.carmart.user.Role;
import com.carmart.user.User;
import com.carmart.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.awt.Color;
import java.math.BigDecimal;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Idempotent demo data: users are keyed by email and listings by VIN, so restarts never duplicate rows.
 * Photos are generated placeholders, never real vehicle photos.
 */
@Component
public class DemoDataSeeder {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    static final int LISTING_COUNT = 48;

    record Model(String make, String model, String[] trims, BodyType body, Fuel fuel, Drivetrain drive, String engine,
                 int hp, int mpgCity, int mpgHwy, int seats, int basePrice, String[] features) {}

    private static final String[] COMMON = {"Backup camera", "Bluetooth", "Apple CarPlay", "Android Auto", "Keyless entry"};
    private static final String[] LUX = {"Heated seats", "Leather seats", "Sunroof", "Navigation", "Blind spot monitor", "Premium audio"};
    private static final String[] SAFE = {"Adaptive cruise control", "Lane keep assist", "Automatic emergency braking"};

    static final List<Model> CATALOG = List.of(
            new Model("Toyota", "Camry", new String[] {"LE", "SE", "XSE"}, BodyType.SEDAN, Fuel.GASOLINE, Drivetrain.FWD, "2.5L I4", 203, 28, 39, 5, 29000, SAFE),
            new Model("Toyota", "RAV4", new String[] {"LE", "XLE", "Limited"}, BodyType.SUV, Fuel.HYBRID, Drivetrain.AWD, "2.5L I4 Hybrid", 219, 41, 38, 5, 33000, SAFE),
            new Model("Toyota", "Tacoma", new String[] {"SR5", "TRD Off-Road"}, BodyType.PICKUP, Fuel.GASOLINE, Drivetrain.FOUR_WD, "3.5L V6", 278, 18, 22, 5, 36000, COMMON),
            new Model("Honda", "Civic", new String[] {"LX", "Sport", "Touring"}, BodyType.SEDAN, Fuel.GASOLINE, Drivetrain.FWD, "2.0L I4", 158, 31, 40, 5, 25000, SAFE),
            new Model("Honda", "CR-V", new String[] {"EX", "EX-L", "Sport Touring"}, BodyType.SUV, Fuel.HYBRID, Drivetrain.AWD, "2.0L I4 Hybrid", 204, 40, 34, 5, 34000, SAFE),
            new Model("Honda", "Odyssey", new String[] {"EX-L", "Elite"}, BodyType.MINIVAN, Fuel.GASOLINE, Drivetrain.FWD, "3.5L V6", 280, 19, 28, 8, 39000, LUX),
            new Model("Ford", "F-150", new String[] {"XLT", "Lariat", "Platinum"}, BodyType.PICKUP, Fuel.GASOLINE, Drivetrain.FOUR_WD, "3.5L EcoBoost V6", 400, 18, 24, 6, 48000, COMMON),
            new Model("Ford", "Mustang", new String[] {"EcoBoost", "GT"}, BodyType.COUPE, Fuel.GASOLINE, Drivetrain.RWD, "5.0L V8", 480, 15, 24, 4, 42000, LUX),
            new Model("Ford", "Mustang Mach-E", new String[] {"Select", "Premium", "GT"}, BodyType.SUV, Fuel.ELECTRIC, Drivetrain.AWD, "Dual motor", 346, 0, 0, 5, 45000, SAFE),
            new Model("Chevrolet", "Silverado 1500", new String[] {"LT", "RST", "High Country"}, BodyType.PICKUP, Fuel.DIESEL, Drivetrain.FOUR_WD, "3.0L Duramax I6", 305, 23, 29, 6, 47000, COMMON),
            new Model("Chevrolet", "Equinox", new String[] {"LT", "RS"}, BodyType.SUV, Fuel.GASOLINE, Drivetrain.FWD, "1.5L Turbo I4", 175, 26, 31, 5, 28000, COMMON),
            new Model("Chevrolet", "Corvette", new String[] {"1LT", "2LT", "3LT"}, BodyType.CONVERTIBLE, Fuel.GASOLINE, Drivetrain.RWD, "6.2L V8", 490, 15, 27, 2, 72000, LUX),
            new Model("Tesla", "Model 3", new String[] {"Long Range", "Performance"}, BodyType.SEDAN, Fuel.ELECTRIC, Drivetrain.AWD, "Dual motor", 425, 0, 0, 5, 42000, SAFE),
            new Model("Tesla", "Model Y", new String[] {"Long Range", "Performance"}, BodyType.SUV, Fuel.ELECTRIC, Drivetrain.AWD, "Dual motor", 384, 0, 0, 5, 46000, SAFE),
            new Model("BMW", "3 Series", new String[] {"330i", "330i xDrive", "M340i"}, BodyType.SEDAN, Fuel.GASOLINE, Drivetrain.AWD, "2.0L Turbo I4", 255, 26, 34, 5, 45000, LUX),
            new Model("BMW", "X5", new String[] {"sDrive40i", "xDrive40i", "xDrive50e"}, BodyType.SUV, Fuel.PLUG_IN_HYBRID, Drivetrain.AWD, "3.0L Turbo I6 PHEV", 483, 25, 29, 5, 66000, LUX),
            new Model("Mercedes-Benz", "C-Class", new String[] {"300", "300 4MATIC"}, BodyType.SEDAN, Fuel.GASOLINE, Drivetrain.AWD, "2.0L Turbo I4", 255, 25, 35, 5, 47000, LUX),
            new Model("Mercedes-Benz", "GLE", new String[] {"350", "450 4MATIC"}, BodyType.SUV, Fuel.GASOLINE, Drivetrain.AWD, "3.0L Turbo I6", 375, 20, 26, 5, 62000, LUX),
            new Model("Audi", "A4", new String[] {"Premium", "Premium Plus"}, BodyType.SEDAN, Fuel.GASOLINE, Drivetrain.AWD, "2.0L Turbo I4", 261, 25, 32, 5, 42000, LUX),
            new Model("Audi", "Q5", new String[] {"Premium", "Prestige"}, BodyType.SUV, Fuel.GASOLINE, Drivetrain.AWD, "2.0L Turbo I4", 261, 23, 28, 5, 46000, LUX),
            new Model("Subaru", "Outback", new String[] {"Premium", "Limited", "Wilderness"}, BodyType.WAGON, Fuel.GASOLINE, Drivetrain.AWD, "2.5L H4", 182, 26, 32, 5, 32000, SAFE),
            new Model("Mazda", "MX-5 Miata", new String[] {"Sport", "Club", "Grand Touring"}, BodyType.CONVERTIBLE, Fuel.GASOLINE, Drivetrain.RWD, "2.0L I4", 181, 26, 34, 2, 30000, COMMON),
            new Model("Volkswagen", "Golf GTI", new String[] {"S", "SE", "Autobahn"}, BodyType.HATCHBACK, Fuel.GASOLINE, Drivetrain.FWD, "2.0L Turbo I4", 241, 24, 34, 5, 32000, COMMON),
            new Model("Hyundai", "Ioniq 5", new String[] {"SE", "SEL", "Limited"}, BodyType.HATCHBACK, Fuel.ELECTRIC, Drivetrain.AWD, "Dual motor", 320, 0, 0, 5, 44000, SAFE),
            new Model("Porsche", "911", new String[] {"Carrera", "Carrera S"}, BodyType.COUPE, Fuel.GASOLINE, Drivetrain.RWD, "3.0L Twin-Turbo H6", 443, 18, 24, 4, 115000, LUX));

    record Place(String city, String state) {}
    private static final List<Place> PLACES = List.of(new Place("Boston", "MA"), new Place("Cambridge", "MA"),
            new Place("Providence", "RI"), new Place("Hartford", "CT"), new Place("Manchester", "NH"),
            new Place("Portland", "ME"), new Place("New York", "NY"), new Place("Newark", "NJ"));
    private static final String[] COLOR_NAMES = {"Black", "White", "Silver", "Gray", "Blue", "Red", "Green"};
    private static final Color[] COLORS = {new Color(0x1C1D21), new Color(0xF1F1EE), new Color(0xB8BCC2),
            new Color(0x5F646B), new Color(0x1F4E8C), new Color(0xA3182A), new Color(0x2F5D46)};
    private static final String VIN_CHARS = "ABCDEFGHJKLMNPRSTUVWXYZ0123456789";

    private final AppProperties props;
    private final UserRepository users;
    private final ListingRepository listings;
    private final PasswordEncoder encoder;
    private final ImageService images;
    private final StorageService storage;
    private final SearchOutbox outbox;
    private final TransactionTemplate tx;
    private final String demoPassword;

    public DemoDataSeeder(AppProperties props, UserRepository users, ListingRepository listings, PasswordEncoder encoder,
                          ImageService images, StorageService storage, SearchOutbox outbox, TransactionTemplate tx,
                          @Value("${DEMO_PASSWORD:}") String demoPassword) {
        this.props = props;
        this.users = users;
        this.listings = listings;
        this.encoder = encoder;
        this.images = images;
        this.storage = storage;
        this.outbox = outbox;
        this.tx = tx;
        this.demoPassword = demoPassword;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(10)
    public void seed() {
        if (!props.seed()) return;
        if (demoPassword.isBlank()) {
            log.warn("SEED_DEMO_DATA is on but DEMO_PASSWORD is empty; skipping demo data");
            return;
        }
        User admin = user("admin@carmart.local", "Avery Admin", Role.ADMIN, null);
        User agent = user("agent@carmart.local", "Sam Rivera", Role.AGENT, new BigDecimal("0.0200"));
        user("agent2@carmart.local", "Jordan Lee", Role.AGENT, new BigDecimal("0.0250"));
        user("customer@carmart.local", "Casey Morgan", Role.CUSTOMER, null);

        int created = 0;
        for (int i = 0; i < LISTING_COUNT; i++) {
            var rnd = new Random(42L + i); // per-listing seed: same VIN and data on every run, even when others are skipped
            String vin = vin(rnd);
            Model m = CATALOG.get(i % CATALOG.size());
            int colorIdx = rnd.nextInt(COLORS.length);
            int age = rnd.nextInt(8);
            int miles = age == 0 ? rnd.nextInt(40) : age * (8000 + rnd.nextInt(6000));
            Place place = PLACES.get(rnd.nextInt(PLACES.size()));
            String trim = m.trims()[rnd.nextInt(m.trims().length)];
            boolean callForPrice = i % 23 == 7;
            ListingStatus status = i < 3 ? ListingStatus.PENDING : i % 11 == 5 ? ListingStatus.RESERVED
                    : i % 17 == 9 ? ListingStatus.SOLD : ListingStatus.PUBLISHED;
            if (listings.existsByVin(vin)) continue;

            tx.executeWithoutResult(s -> {
                var l = new Listing(vin, status == ListingStatus.PENDING ? ListingStatus.PENDING : ListingStatus.PUBLISHED,
                        status == ListingStatus.PENDING ? agent : admin);
                l.setMake(m.make());
                l.setModel(m.model());
                l.setTrimLevel(trim);
                l.setBodyType(m.body());
                l.setFuel(m.fuel());
                l.setTransmission(m.model().equals("MX-5 Miata") || m.model().equals("Golf GTI") ? Transmission.MANUAL : Transmission.AUTOMATIC);
                l.setDrivetrain(m.drive());
                l.setYear((short) (2026 - age));
                l.setMileage(miles);
                l.setPrice(callForPrice ? null : roundTo(m.basePrice() * Math.pow(0.88, age) * (0.95 + rnd.nextDouble() * 0.1), 250));
                l.setCondition(age == 0 ? Condition.NEW : age <= 3 && miles < 40000 ? Condition.CERTIFIED : Condition.USED);
                l.setExteriorColor(COLOR_NAMES[colorIdx]);
                l.setInteriorColor(rnd.nextBoolean() ? "Black" : "Tan");
                l.setEngine(m.engine());
                l.setHorsepower((short) m.hp());
                if (m.mpgCity() > 0) { l.setMpgCity((short) m.mpgCity()); l.setMpgHwy((short) m.mpgHwy()); }
                l.setSeats((short) m.seats());
                l.setOwners((short) (age == 0 ? 0 : 1 + rnd.nextInt(Math.min(3, age))));
                l.setAccidentFree(rnd.nextInt(5) != 0);
                l.setCity(place.city());
                l.setState(place.state());
                l.setFeatures(features(m, rnd));
                l.setDescription("This " + (2026 - age) + " " + m.make() + " " + m.model() + " " + trim + " in " + COLOR_NAMES[colorIdx].toLowerCase()
                        + " has passed our multi-point inspection. Clean title, " + m.engine() + " with " + m.hp()
                        + " hp, and it is ready for a test drive at our " + place.city() + " lot.");
                listings.save(l);
                if (status == ListingStatus.RESERVED || status == ListingStatus.SOLD) l.transitionTo(status);
                boolean tall = m.body() == BodyType.SUV || m.body() == BodyType.PICKUP || m.body() == BodyType.MINIVAN;
                for (var view : PlaceholderImages.View.values()) {
                    var r = images.process(PlaceholderImages.draw(COLORS[colorIdx], view, tall));
                    String base = "listings/" + l.getId() + "/" + UUID.randomUUID();
                    storage.put(base + "-thumb.jpg", r.thumb(), "image/jpeg");
                    storage.put(base + "-large.jpg", r.large(), "image/jpeg");
                    l.addPhoto(base + "-thumb.jpg", base + "-large.jpg");
                }
                outbox.enqueue(l.getId());
            });
            created++;
        }
        if (created > 0) log.info("Seeded {} demo listings", created);
    }

    private User user(String email, String name, Role role, BigDecimal rate) {
        return users.findByEmailIgnoreCase(email).orElseGet(() -> {
            var u = new User(email, encoder.encode(demoPassword), name, "+1 617 555 01" + (10 + email.length() % 89), role);
            u.setCommissionRate(rate);
            return users.save(u);
        });
    }

    private static List<String> features(Model m, Random rnd) {
        var f = new java.util.ArrayList<>(List.of(COMMON));
        for (String s : m.features()) if (rnd.nextInt(4) != 0 && !f.contains(s)) f.add(s);
        return f;
    }

    private static int roundTo(double v, int step) { return (int) (Math.round(v / step) * step); }

    private static String vin(Random rnd) {
        var sb = new StringBuilder("1CM");
        while (sb.length() < 17) sb.append(VIN_CHARS.charAt(rnd.nextInt(VIN_CHARS.length())));
        return sb.toString();
    }
}
