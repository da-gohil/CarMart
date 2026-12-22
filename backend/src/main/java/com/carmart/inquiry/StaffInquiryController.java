package com.carmart.inquiry;

import com.carmart.auth.AppUserDetails;
import com.carmart.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Validated
@Tag(name = "Inquiries (staff)")
public class StaffInquiryController {
    private final InquiryService service;

    public StaffInquiryController(InquiryService service) { this.service = service; }

    @GetMapping("/staff/inquiries")
    @Operation(summary = "Inquiry queue: scope=mine|unassigned (agents) or all (admins only)")
    public PageResponse<InquiryDtos.QueueItem> queue(@AuthenticationPrincipal AppUserDetails me,
                                                     @RequestParam(defaultValue = "mine") @Pattern(regexp = "mine|unassigned|all") String scope,
                                                     @RequestParam(required = false) InquiryStatus status,
                                                     @RequestParam(defaultValue = "0") @Min(0) int page,
                                                     @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.queue(scope, status, page, size, me);
    }

    @GetMapping("/staff/inquiries/{id}")
    public InquiryDtos.Detail detail(@PathVariable long id, @AuthenticationPrincipal AppUserDetails me) {
        return service.detail(id, me);
    }

    @PostMapping("/staff/inquiries/{id}/claim")
    @Operation(summary = "Take an unassigned inquiry (409 if someone already has it)")
    public InquiryDtos.Detail claim(@PathVariable long id, @AuthenticationPrincipal AppUserDetails me) {
        return service.claim(id, me);
    }

    @PostMapping("/staff/inquiries/{id}/replies")
    @Operation(summary = "Reply to the customer (emailed to them); NEW becomes CONTACTED")
    public InquiryDtos.Detail reply(@PathVariable long id, @Valid @RequestBody InquiryDtos.ReplyRequest body,
                                    @AuthenticationPrincipal AppUserDetails me) {
        return service.reply(id, body.body(), me);
    }

    @PostMapping("/staff/inquiries/{id}/status")
    @Operation(summary = "Mark CONTACTED or CLOSED (admins may reopen a CLOSED inquiry). SOLD goes through /sell.")
    public InquiryDtos.Detail status(@PathVariable long id, @Valid @RequestBody InquiryDtos.StatusRequest body,
                                     @AuthenticationPrincipal AppUserDetails me) {
        return service.changeStatus(id, body.status(), me);
    }

    @GetMapping("/staff/agents")
    @Operation(summary = "Enabled sales agents, for the reassign dropdown")
    public List<InquiryDtos.Agent> agents() {
        return service.agents();
    }

    @PostMapping("/admin/inquiries/{id}/assign")
    @Operation(summary = "Reassign an inquiry to another agent (admin)")
    public InquiryDtos.Detail assign(@PathVariable long id, @Valid @RequestBody InquiryDtos.AssignRequest body,
                                     @AuthenticationPrincipal AppUserDetails me) {
        return service.assign(id, body.agentId(), me);
    }
}
