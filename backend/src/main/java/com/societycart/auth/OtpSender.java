package com.societycart.auth;

/**
 * Delivers an OTP to a phone. Production sends through an HTTPS gateway.
 */
public interface OtpSender {
    void send(String phone, String code);
}
