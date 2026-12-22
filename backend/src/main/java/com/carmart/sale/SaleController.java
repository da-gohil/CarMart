package com.carmart.sale;

import com.carmart.auth.AppUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff")
@Validated
@Tag(name = "Sales (staff)")
public class SaleController {
    private final SaleService service;

    public SaleController(SaleService service) { this.service = service; }

    @PostMapping("/inquiries/{id}/sell")
    @Operation(summary = "Mark the inquiry SOLD at a final price: records the sale and commission and marks the car SOLD")
    public SaleDtos.Item sell(@PathVariable long id, @Valid @RequestBody SaleDtos.SellRequest body,
                              @AuthenticationPrincipal AppUserDetails me) {
        return service.sell(id, body.salePrice(), me);
    }

    @GetMapping("/sales/mine")
    @Operation(summary = "The caller's sales with commission, plus totals")
    public SaleDtos.Mine mine(@AuthenticationPrincipal AppUserDetails me,
                              @RequestParam(defaultValue = "0") @Min(0) int page,
                              @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.mine(me.id(), page, size);
    }
}
