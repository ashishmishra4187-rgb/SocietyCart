package com.societycart.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Profile("prod")
@Order(-160)
public class SecurityEvents extends OncePerRequestFilter {
    private record Failures(int count, long next, long expires) {}
    private final Map<String, Failures> failures = new HashMap<>();
    private static final org.slf4j.Logger log = LoggerFactory.getLogger(SecurityEvents.class);

    private synchronized long waitSeconds(String address, long now) {
        var f = failures.get(address);
        return f == null ? 0 : Math.max(0, f.next - now);
    }

    synchronized void failed(String address, long now) {
        var old = failures.get(address);
        if (failures.size() >= 10000) {
            failures.values().removeIf(v -> v.expires <= now);
            if (old == null && failures.size() >= 10000) return;
        }
        int count = old == null || old.expires <= now ? 1 : Math.min(10, old.count + 1);
        long seconds = count < 5 ? 0 : 2L << (count - 5);
        failures.put(address, new Failures(count, now + seconds, now + 600));
    }

    @Override protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getServletPath();
        boolean login = req.getMethod().equals("POST") && Set.of("/api/auth/login","/api/auth/verify",
                "/api/auth/otp","/api/auth/signup","/api/auth/register").contains(path);
        String address = req.getRemoteAddr();
        if (login) {
            long wait = waitSeconds(address,System.currentTimeMillis()/1000);
            if (wait > 0) {
                res.setStatus(429);
                res.setHeader("Retry-After", Long.toString(wait));
                return;
            }
        }
        chain.doFilter(req,res);
        int status = res.getStatus();
        if (login && status >= 400 && status < 500 && status != 429)
            failed(address,System.currentTimeMillis()/1000);
        if (login || status == 403 || status == 429)
            log.info("security event={} method={} status={}",login ? "authentication" : "access",req.getMethod(),status);
    }
}
