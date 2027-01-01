package com.societycart.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyOtpRequest(
        @NotBlank
        @jakarta.validation.constraints.Size(max = 254)
        @com.fasterxml.jackson.annotation.JsonAlias("email")
        String phone,

        @NotBlank(message = "Code is required")
        @Pattern(regexp = "^\\d{6}$", message = "Enter the 6-digit code")
        String otp
) {
}
