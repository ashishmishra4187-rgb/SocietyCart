package com.societycart.domain.fulfillment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.societycart.dto.SupplierPOPayload;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;

@Component
public class SupplierGateway {
    private final boolean production;
    private final URI url;
    private final String token;
    private final ObjectMapper json;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

    public SupplierGateway(Environment env, ObjectMapper json,
                           @Value("${SUPPLIER_URL:}") String endpoint,
                           @Value("${SUPPLIER_TOKEN:}") String token) {
        production = env.matchesProfiles("prod");
        url = URI.create(endpoint);
        this.token = token;
        this.json = json;
        if (production && (!endpoint.isEmpty() || !token.isEmpty()) &&
            (!"https".equalsIgnoreCase(url.getScheme()) || url.getHost()==null || url.getUserInfo()!=null
             || url.getFragment()!=null || token.isBlank())) {
            throw new IllegalStateException("Supply an HTTPS supplier endpoint and bearer token together");
        }
    }

    public void dispatch(SupplierPOPayload po) {
        if (!production) return;
        if (token.isBlank()) throw new Unavailable();
        // Send only the aggregate order. Keep individual packing slips within SocietyCart.
        var payload = Map.of("poolId",po.poolWindowId(), "societyId",po.societyId(),
                "address",po.societyAddress(), "productId",po.productId(), "unit",po.unit(),
                "quantity",po.totalBulkUnits(), "unitPrice",po.wholesaleUnitCost(),
                "purchaseOrderNumber",po.purchaseOrderNumber());
        try {
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(5))
                    .header("Authorization","Bearer "+token).header("Content-Type","application/json")
                    .header("Idempotency-Key",po.poolWindowId().toString())
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
            int status = client.send(request,HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status == 200 || status == 201) return;
        } catch (IOException e) {
            // Unknown outcome. Retry only with the original pool ID.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new Unavailable();
    }

    public static final class Unavailable extends RuntimeException {}
}
