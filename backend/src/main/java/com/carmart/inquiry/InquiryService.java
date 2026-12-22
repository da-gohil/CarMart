package com.carmart.inquiry;

import com.carmart.auth.AppUserDetails;
import com.carmart.common.PageResponse;
import com.carmart.common.Text;
import com.carmart.listing.ListingRepository;
import com.carmart.listing.ListingStatus;
import com.carmart.user.Role;
import com.carmart.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class InquiryService {
    private static final Sort NEWEST = Sort.by(Sort.Direction.DESC, "createdAt");

    private final InquiryRepository inquiries;
    private final InquiryReplyRepository replies;
    private final ListingRepository listings;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public InquiryService(InquiryRepository inquiries, InquiryReplyRepository replies, ListingRepository listings,
                          UserRepository users, ApplicationEventPublisher events) {
        this.inquiries = inquiries;
        this.replies = replies;
        this.listings = listings;
        this.users = users;
        this.events = events;
    }

    @Transactional
    public InquiryDtos.Created create(long listingId, InquiryDtos.CreateRequest req, AppUserDetails me) {
        var listing = listings.findById(listingId)
                .filter(l -> l.getStatus().publiclyVisible())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found"));
        if (listing.getStatus() == ListingStatus.SOLD) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This car has already been sold");
        }
        var inquiry = inquiries.save(new Inquiry(listing, me == null ? null : users.getReferenceById(me.id()),
                required(req.name(), "name"), req.email().trim().toLowerCase(), Text.clean(req.phone()),
                required(req.message(), "message")));
        events.publishEvent(new InquiryEvents.Created(inquiry.getId(), inquiry.getName(), inquiry.getEmail(),
                listing.title(), inquiry.getMessage()));
        return new InquiryDtos.Created(inquiry.getId(), inquiry.getStatus(), inquiry.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public PageResponse<InquiryDtos.Mine> mine(long customerId, int page, int size) {
        var result = inquiries.findByCustomerId(customerId, PageRequest.of(page, size, NEWEST));
        var byInquiry = repliesOf(result.getContent());
        return PageResponse.of(result, i -> new InquiryDtos.Mine(i.getId(), i.getListing().getId(), i.getListing().title(),
                i.getMessage(), i.getStatus(), i.getCreatedAt(), byInquiry.getOrDefault(i.getId(), List.of())));
    }

    @Transactional(readOnly = true)
    public PageResponse<InquiryDtos.QueueItem> queue(String scope, InquiryStatus status, int page, int size, AppUserDetails me) {
        var pageable = PageRequest.of(page, size, NEWEST);
        var result = switch (scope) {
            case "mine" -> inquiries.queue(status, false, me.id(), pageable);
            case "unassigned" -> inquiries.queue(status, true, null, pageable);
            default -> {
                if (!me.isAdmin()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can see all inquiries");
                yield inquiries.queue(status, false, null, pageable);
            }
        };
        return PageResponse.of(result, InquiryDtos.QueueItem::of);
    }

    @Transactional(readOnly = true)
    public InquiryDtos.Detail detail(long id, AppUserDetails me) {
        var i = find(id);
        if (!me.isAdmin() && i.getAgent() != null && !i.isAssignedTo(me.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This inquiry is assigned to another agent");
        }
        return new InquiryDtos.Detail(InquiryDtos.QueueItem.of(i), i.getListing().getStatus().name(), i.getMessage(),
                i.getAgent() == null ? null : i.getAgent().getCommissionRate(),
                repliesOf(List.of(i)).getOrDefault(i.getId(), List.of()));
    }

    @Transactional
    public InquiryDtos.Detail claim(long id, AppUserDetails me) {
        // Commission is earned by agents; admins hand inquiries out with /api/admin/inquiries/{id}/assign.
        if (me.role() != com.carmart.user.Role.AGENT) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only sales agents can claim inquiries");
        if (inquiries.claim(id, users.getReferenceById(me.id()), Instant.now()) == 0) {
            find(id);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This inquiry has already been claimed or is closed");
        }
        return detail(id, me);
    }

    @Transactional
    public InquiryDtos.Detail reply(long id, String body, AppUserDetails me) {
        var i = findWorkable(id, me);
        String text = required(body, "body");
        replies.save(new InquiryReply(i, users.getReferenceById(me.id()), text));
        i.replied();
        events.publishEvent(new InquiryEvents.Replied(i.getId(), i.getName(), i.getEmail(), i.getListing().title(), text));
        return detail(id, me);
    }

    @Transactional
    public InquiryDtos.Detail changeStatus(long id, InquiryStatus status, AppUserDetails me) {
        findWorkable(id, me).changeStatus(status, me.isAdmin());
        return detail(id, me);
    }

    @Transactional
    public InquiryDtos.Detail assign(long id, long agentId, AppUserDetails me) {
        var agent = users.findById(agentId)
                .filter(u -> u.getRole() == Role.AGENT && u.isEnabled())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an active sales agent"));
        find(id).assign(agent);
        return detail(id, me);
    }

    @Transactional(readOnly = true)
    public List<InquiryDtos.Agent> agents() {
        return users.findByRoleAndEnabledTrue(Role.AGENT).stream()
                .map(u -> new InquiryDtos.Agent(u.getId(), u.getFullName())).toList();
    }

    /** Loads an inquiry the caller may act on: its assignee, or any admin. */
    public Inquiry findWorkable(long id, AppUserDetails me) {
        var i = find(id);
        if (!me.isAdmin() && !i.isAssignedTo(me.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the assigned agent can work on this inquiry");
        }
        return i;
    }

    private Inquiry find(long id) {
        return inquiries.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Inquiry not found"));
    }

    private Map<Long, List<InquiryDtos.Reply>> repliesOf(List<Inquiry> list) {
        if (list.isEmpty()) return Map.of();
        return replies.findByInquiryIdInOrderByCreatedAtAsc(list.stream().map(Inquiry::getId).toList()).stream()
                .collect(Collectors.groupingBy(r -> r.getInquiry().getId(),
                        Collectors.mapping(InquiryDtos.Reply::of, Collectors.toList())));
    }

    /** Text that is blank once HTML is stripped is rejected like a blank field. */
    private static String required(String raw, String field) {
        String s = Text.clean(raw);
        if (s == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " must not be blank");
        return s;
    }
}
