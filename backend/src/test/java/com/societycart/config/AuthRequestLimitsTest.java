package com.societycart.config;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AuthRequestLimitsTest {
    @Test void separatesClientsAndResetsAfterWindow() {
        var limit = new AuthRequestLimits();
        for (int i = 0; i < 12; i++) assertTrue(limit.allow("first", false, 1));
        assertFalse(limit.allow("first", false, 1));
        assertTrue(limit.allow("second", false, 1));
        assertTrue(limit.allow("first", true, 1));
        assertTrue(limit.allow("first", false, 2));
    }
}
