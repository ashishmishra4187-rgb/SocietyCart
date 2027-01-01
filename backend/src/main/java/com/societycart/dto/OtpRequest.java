package com.societycart.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OtpRequest(
        @NotBlank
        @jakarta.validation.constraints.Size(max = 254)
        @com.fasterxml.jackson.annotation.JsonAlias("email")
        String phone
) {
}
