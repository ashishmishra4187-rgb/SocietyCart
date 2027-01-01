package com.societycart.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Profile("prod")
@Order(-150)
public class AuthRequestLimits extends OncePerRequestFilter {
    private final Map<String, Integer> counts = new HashMap<>();
    private long minute = -1;

    synchronized boolean allow(String address, boolean verify, long window) {
        if (minute != window) {
            counts.clear();
            minute = window;
        }
        String key = address + (verify ? ":verify" : ":send");
        if (counts.size() >= 10000 && !counts.containsKey(key)) return false;
        return counts.merge(key, 1, Integer::sum) <= (verify ? 30 : 12);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws IOException, ServletException {
        String path = request.getServletPath();
        if ("POST".equals(request.getMethod()) && path.startsWith("/api/auth/")
                && !path.equals("/api/auth/logout")) {
            long seconds = System.currentTimeMillis() / 1000;
            if (!allow(request.getRemoteAddr(), path.endsWith("/verify"), seconds / 60)) {
                response.setStatus(429);
                response.setHeader("Retry-After", Long.toString(60 - seconds % 60));
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
