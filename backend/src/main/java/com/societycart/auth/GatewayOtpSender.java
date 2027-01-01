package com.societycart.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;

@Component
@Profile("prod")
public final class GatewayOtpSender implements OtpSender {
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();
    private final URI endpoint;
    private final String origin;

    boolean usesEmail() {
        return endpoint.getHost() != null && endpoint.getHost().endsWith(".aws.neon.tech")
                && endpoint.getPath().endsWith("/auth");
    }

    boolean verifyEmail(String email, String code) {
        return exchange("/sign-in/email-otp", Map.of("email", email, "otp", code), email);
    }

    private boolean exchange(String path, Map<String,String> payload, String expectedEmail) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint + path))
                    .timeout(Duration.ofSeconds(10))
                    .header("Origin", origin)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                var body = json.readTree(response.body());
                if (expectedEmail == null) return body.path("success").asBoolean();
                var user = body.path("user");
                return user.path("emailVerified").asBoolean()
                        && expectedEmail.equalsIgnoreCase(user.path("email").asText());
            }
            if (expectedEmail != null && response.statusCode() == 400) return false;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (IOException ignored) {
            // Keep provider responses and OTPs out of logs.
        }
        throw new Unavailable();
    }
    private final String token;
    private final ObjectMapper json;

    public GatewayOtpSender(@Value("${OTP_GATEWAY_URL}") URI endpoint,
                            @Value("${OTP_GATEWAY_TOKEN:}") String token,
                            @Value("${societycart.cors.allowed-origins}") String origin,
                            ObjectMapper json) {
        this.endpoint = endpoint;
        this.origin = origin;
        URI site = URI.create(origin);
        if (!https(endpoint) || !https(site) || !site.getPath().isEmpty()
                || site.getQuery()!=null || (!usesEmail() && token.isBlank())) {
            throw new IllegalStateException("Configure an HTTPS site origin, HTTPS OTP gateway and bearer token");
        }

        this.token = token;
        this.json = json;
    }

    private static boolean https(URI uri) {
        return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost()!=null
                && uri.getUserInfo()==null && uri.getFragment()==null;
    }

    @Override
    public void send(String phone, String code) {
        if (usesEmail()) {
            if (!exchange("/email-otp/send-verification-otp", Map.of("email", phone, "type", "sign-in"), null))
                throw new Unavailable();
            return;
        }
        try {
            String body = json.writeValueAsString(Map.of("to",phone,
                    "message","Your SocietyCart verification code is " + code + ". Do not share it."));
            HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(6))
                    .header("Authorization","Bearer " + token)
                    .header("Content-Type","application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            int status = client.send(request,HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status >= 200 && status < 300) return;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            // Do not include provider messages, codes or phone numbers in errors.
        }
        throw new Unavailable();
    }

    public static final class Unavailable extends RuntimeException {}
}
