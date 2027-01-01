package com.societycart.config;

import dev.samstevens.totp.code.DefaultCodeGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AdminFactorTest {
    private MockHttpServletRequest answer(Map<String,String> stage, String code) {
        var request = new MockHttpServletRequest();
        request.addHeader("X-MFA-Ticket",stage.get("ticket"));
        request.addHeader("X-MFA-Answer",code);
        return request;
    }

    @Test void enrollmentReplayAndRecovery() throws Exception {
        var db = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";DB_CLOSE_DELAY=-1","sa",""));
        db.execute("create table admin_factors(principal_id uuid primary key,ciphertext varchar(256),recovery_hash varchar(64),last_step bigint)");
        var env = new MockEnvironment();
        env.setActiveProfiles("prod");
        String setup = UUID.randomUUID().toString();
        var factor = new AdminFactor(db,env,setup,Base64.getEncoder().encodeToString(new byte[32]));
        assertTrue(factor.required());
        var id = UUID.randomUUID();
        var req = new MockHttpServletRequest();
        var bad = factor.check(id,req);
        assertThrows(ResponseStatusException.class,()->factor.check(id,answer(bad,"wrong")));
        var first = factor.check(id,req);
        assertEquals("setup",first.get("stage"));
        var enroll = factor.check(id,answer(first,setup));
        assertEquals("enroll",enroll.get("stage"));
        assertEquals(id,factor.owner(enroll.get("ticket")));
        long t = java.time.Instant.now().getEpochSecond()/30;
        var generator = new DefaultCodeGenerator();
        String code = generator.generate(enroll.get("secret"),t);
        assertNull(factor.check(id,answer(enroll,code)));
        assertThrows(ResponseStatusException.class,()->factor.owner(enroll.get("ticket")));
        assertFalse(db.queryForObject("select ciphertext from admin_factors",String.class).contains(enroll.get("secret")));
        var next = factor.check(id,req);
        assertEquals("code",next.get("stage"));
        assertThrows(ResponseStatusException.class,()->factor.check(id,answer(next,code)));
        assertNull(factor.check(id,answer(factor.check(id,req),generator.generate(enroll.get("secret"),t+1))));
        var replacement = factor.check(id,answer(factor.check(id,req),enroll.get("recovery")));
        assertNull(factor.check(id,answer(replacement,generator.generate(replacement.get("secret"),t))));
        assertThrows(ResponseStatusException.class,()->factor.check(id,answer(factor.check(id,req),enroll.get("recovery"))));
        assertThrows(ResponseStatusException.class,()->factor.check(id,answer(factor.check(id,req),setup)));
    }
}
