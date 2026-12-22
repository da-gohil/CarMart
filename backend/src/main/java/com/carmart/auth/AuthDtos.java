package com.carmart.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record LoginRequest(@NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 128) String password) {}

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 128, message = "must be 8–128 characters") String password,
            @NotBlank @Size(max = 120) String fullName,
            @Pattern(regexp = "^[0-9+()\\-. ]{7,30}$", message = "is not a valid phone number") String phone) {}

    public record MeResponse(long id, String email, String fullName, String role) {
        static MeResponse of(AppUserDetails u) { return new MeResponse(u.id(), u.email(), u.fullName(), u.role().name()); }
    }
}
