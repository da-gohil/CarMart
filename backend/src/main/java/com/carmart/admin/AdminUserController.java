package com.carmart.admin;

import com.carmart.auth.AppUserDetails;
import com.carmart.common.PageResponse;
import com.carmart.user.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/admin/users")
@Validated
@Tag(name = "Users (admin)")
public class AdminUserController {
    private final AdminUserService service;

    public AdminUserController(AdminUserService service) { this.service = service; }

    public record UpdateUserRequest(@NotNull Role role,
                                    @DecimalMin("0") @DecimalMax("0.5") @Digits(integer = 1, fraction = 4) BigDecimal commissionRate,
                                    @NotNull Boolean enabled) {}

    @GetMapping
    @Operation(summary = "Search users by email or name, optionally by role")
    public PageResponse<AdminUserService.UserRow> search(@RequestParam(required = false) @Size(max = 100) String q,
                                                         @RequestParam(required = false) Role role,
                                                         @RequestParam(defaultValue = "0") @Min(0) int page,
                                                         @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return service.search(q, role, page, size);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change role, agent commission rate (fraction, 0–0.5) and enabled; signs the user out")
    public AdminUserService.UserRow update(@PathVariable long id, @Valid @RequestBody UpdateUserRequest body,
                                           @AuthenticationPrincipal AppUserDetails me) {
        return service.update(id, body.role(), body.commissionRate(), body.enabled(), me);
    }
}
