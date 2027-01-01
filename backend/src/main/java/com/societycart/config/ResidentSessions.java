package com.societycart.config;

import jakarta.servlet.http.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Matches the single-instance, in-memory servlet session store. */
@Component
public class ResidentSessions {
    private final Map<HttpSession, UUID> sessions = new ConcurrentHashMap<>();

    public void track(HttpSession session, UUID id) {
        session.setAttribute("resident-session", new HttpSessionBindingListener() {
            @Override public void valueBound(HttpSessionBindingEvent event) { sessions.put(event.getSession(),id); }
            @Override public void valueUnbound(HttpSessionBindingEvent event) { sessions.remove(event.getSession(),id); }
        });
    }

    public void revoke(UUID id) {
        sessions.forEach((session,owner) -> {
            if (id.equals(owner)) {
                try { session.invalidate(); }
                catch (IllegalStateException expired) { sessions.remove(session); }
            }
        });
    }
}
