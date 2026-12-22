package com.carmart;

import com.carmart.listing.*;
import com.carmart.search.SearchOutbox;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Creates listings the same way services do: entity + outbox row in one transaction. */
@Component
public class TestData {
    private static final AtomicInteger SEQ = new AtomicInteger();
    private final ListingRepository listings;
    private final SearchOutbox outbox;

    public TestData(ListingRepository listings, SearchOutbox outbox) {
        this.listings = listings;
        this.outbox = outbox;
    }

    @Transactional
    public Listing listing(String make, String model, BodyType body, Fuel fuel, Integer price, ListingStatus status) {
        var l = new Listing(String.format("TST%014d", SEQ.incrementAndGet()), ListingStatus.PUBLISHED, null);
        l.setMake(make);
        l.setModel(model);
        l.setBodyType(body);
        l.setFuel(fuel);
        l.setTransmission(Transmission.AUTOMATIC);
        l.setDrivetrain(Drivetrain.AWD);
        l.setYear((short) 2022);
        l.setMileage(20000);
        l.setPrice(price);
        l.setCondition(Condition.USED);
        l.setState("MA");
        l.setCity("Boston");
        l.setFeatures(List.of("Heated seats"));
        listings.save(l);
        if (status != ListingStatus.PUBLISHED) l.transitionTo(status);
        outbox.enqueue(l.getId());
        return l;
    }
}
