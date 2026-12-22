package com.carmart.inquiry;

import com.carmart.auth.AppUserDetails;
import com.carmart.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Validated
@Tag(name = "Inquiries (customer)")
public class InquiryController {
    private final InquiryService service;

    public InquiryController(InquiryService service) { this.service = service; }

    @PostMapping("/listings/{id}/inquiries")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Send an inquiry about a car (guests too; rate-limited per IP). Emails the customer and staff.")
    public InquiryDtos.Created create(@PathVariable long id, @Valid @RequestBody InquiryDtos.CreateRequest body,
                                      @AuthenticationPrincipal AppUserDetails me) {
        return service.create(id, body, me);
    }

    @GetMapping("/me/inquiries")
    @Operation(summary = "The signed-in customer's inquiries with staff replies, newest first")
    public PageResponse<InquiryDtos.Mine> mine(@AuthenticationPrincipal AppUserDetails me,
                                               @RequestParam(defaultValue = "0") @Min(0) int page,
                                               @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.mine(me.id(), page, size);
    }
}
