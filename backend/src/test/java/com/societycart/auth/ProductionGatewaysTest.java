package com.societycart.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.societycart.domain.fulfillment.SupplierGateway;
import com.societycart.dto.SupplierPOPayload;
import java.net.URI;
import java.net.http.*;
import java.util.UUID;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductionGatewaysTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test void rejectPlaintextAndMissingCredentials() {
        assertThrows(IllegalStateException.class, () -> new GatewayOtpSender(
                URI.create("http://sms.invalid"),"token","https://site.invalid",mapper));
        assertThrows(IllegalStateException.class, () -> new GatewayOtpSender(
                URI.create("https://sms.invalid"),"","https://site.invalid",mapper));
    }

    @Test void otpDeliveryRequiresSuccessfulResponse() throws Exception {
        var gateway = new GatewayOtpSender(URI.create("https://sms.invalid"),"token","https://site.invalid",mapper);
        HttpClient client = mock(HttpClient.class);
        ReflectionTestUtils.setField(gateway,"client",client);
        HttpResponse<Void> response = mock(HttpResponse.class);
        doReturn(response).when(client).send(any(),any());
        when(response.statusCode()).thenReturn(503,202);
        assertThrows(GatewayOtpSender.Unavailable.class,()->gateway.send("9999999999","123456"));
        gateway.send("9999999999","123456");
    }

    @Test void supplierRetriesReusePoolKeyAndRequireAcceptance() throws Exception {
        var env = new MockEnvironment();
        env.setActiveProfiles("prod");
        var po = mock(SupplierPOPayload.class);
        when(po.poolWindowId()).thenReturn(UUID.randomUUID());
        when(po.societyId()).thenReturn(UUID.randomUUID());
        when(po.productId()).thenReturn("rice");
        when(po.societyAddress()).thenReturn("test");
        when(po.unit()).thenReturn("kg");
        when(po.totalBulkUnits()).thenReturn(2);
        when(po.wholesaleUnitCost()).thenReturn(BigDecimal.TEN);
        when(po.purchaseOrderNumber()).thenReturn("PO-test");
        var disabled = new SupplierGateway(env,mapper,"","");
        assertThrows(SupplierGateway.Unavailable.class,()->disabled.dispatch(po));
        var gateway = new SupplierGateway(env,mapper,"https://supplier.invalid","token");
        HttpClient client = mock(HttpClient.class);
        ReflectionTestUtils.setField(gateway,"client",client);
        HttpResponse<Void> response = mock(HttpResponse.class);
        doReturn(response).when(client).send(any(),any());
        when(response.statusCode()).thenReturn(503,201);
        assertThrows(SupplierGateway.Unavailable.class,()->gateway.dispatch(po));
        gateway.dispatch(po);
        verify(client,times(2)).send(argThat(r -> r.headers().firstValue("Idempotency-Key")
                .orElseThrow().equals(po.poolWindowId().toString())),any());
        verify(po,never()).packingSlips();
    }
}
