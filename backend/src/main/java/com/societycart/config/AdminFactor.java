package com.societycart.config;

import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** A fresh primary login buys one short-lived, single-use second-factor challenge. */
@Component
public class AdminFactor {
    private final JdbcTemplate db;
    private final String setup;
    private final byte[] key;
    private final boolean required;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Pending> pending = new HashMap<>();
    private record Pending(UUID id, long expires, String secret, String recovery, String previous) {}

    public AdminFactor(JdbcTemplate db, Environment env, @Value("${ADMIN_MFA_SETUP_CODE:}") String setup,
                       @Value("${ADMIN_MFA_KEY:}") String encryptionKey) {
        this.db = db;
        this.setup = setup;
        this.key = Base64.getDecoder().decode(encryptionKey);
        this.required = env.matchesProfiles("prod");
    }

    public boolean required() { return required; }
    private static ResponseStatusException denied() { return new ResponseStatusException(HttpStatus.UNAUTHORIZED); }
    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    private String randomToken() {
        byte[] value = new byte[32];
        random.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }
    private String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes(value)));
        } catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    private String transform(UUID id, String value, boolean encrypt) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            byte[] nonce = new byte[12];
            if (encrypt) random.nextBytes(nonce);
            else nonce = Base64.getDecoder().decode(value.split(":")[0]);
            cipher.init(encrypt ? Cipher.ENCRYPT_MODE : Cipher.DECRYPT_MODE,
                    new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(bytes(id.toString()));
            if (encrypt) return Base64.getEncoder().encodeToString(nonce) + ":" +
                    Base64.getEncoder().encodeToString(cipher.doFinal(bytes(value)));
            return new String(cipher.doFinal(Base64.getDecoder().decode(value.split(":")[1])), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) { throw new IllegalStateException("Authenticator unavailable"); }
    }

    public synchronized UUID owner(String ticket) {
        Pending p = pending.get(ticket);
        if (p == null || p.expires <= System.currentTimeMillis()) throw denied();
        return p.id;
    }

    private Map<String,String> challenge(Pending p, String stage) {
        String ticket = randomToken();
        pending.put(ticket, p);
        if (p.secret != null) return Map.of("stage",stage,"ticket",ticket,"secret",p.secret,"recovery",p.recovery);
        return Map.of("stage",stage,"ticket",ticket);
    }

    public synchronized Map<String,String> check(UUID id, HttpServletRequest request) {
        if (key.length != 32 || setup.length() < 24) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        long now = System.currentTimeMillis();
        pending.values().removeIf(p -> p.expires <= now);
        String ticket = request.getHeader("X-MFA-Ticket");
        String answer = request.getHeader("X-MFA-Answer");
        if (ticket == null) {
            if (pending.size() >= 512) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
            boolean exists = Boolean.TRUE.equals(db.queryForObject(
                    "select count(*) > 0 from admin_factors where principal_id=?", Boolean.class, id));
            return challenge(new Pending(id,now+300000,null,null,null),exists ? "code" : "setup");
        }
        Pending p = pending.remove(ticket);
        if (p == null || !p.id.equals(id) || answer == null || answer.length() > 100) throw denied();
        var rows = db.queryForList("select ciphertext, recovery_hash from admin_factors where principal_id=?", id);
        String previous = rows.isEmpty() ? null : (String)rows.getFirst().get("recovery_hash");
        if (p.secret == null && (previous == null || answer.length() > 6)) {
            if (!MessageDigest.isEqual(bytes(previous == null ? setup : previous),
                    bytes(previous == null ? answer : digest(answer)))) throw denied();
            return challenge(new Pending(id,p.expires,new DefaultSecretGenerator().generate(),randomToken(),previous),"enroll");
        }
        if (!answer.matches("[0-9]{6}")) throw denied();
        String secret = p.secret == null ? transform(id,(String)rows.getFirst().get("ciphertext"),false) : p.secret;
        long step = Instant.now().getEpochSecond()/30;
        long matched = -1;
        try {
            var generator = new DefaultCodeGenerator();
            for (long t = step-1; t <= step+1; t++)
                if (MessageDigest.isEqual(bytes(generator.generate(secret,t)),bytes(answer))) matched = t;
        } catch (Exception e) { throw new IllegalStateException("Authenticator unavailable"); }
        if (matched < 0) throw denied();
        int changed;
        if (p.secret == null)
            changed = db.update("update admin_factors set last_step=? where principal_id=? and recovery_hash=? and last_step<?",
                    matched,id,previous,matched);
        else if (p.previous == null)
            changed = db.update("insert into admin_factors(principal_id,ciphertext,recovery_hash,last_step) values(?,?,?,?)",
                    id,transform(id,secret,true),digest(p.recovery),matched);
        else
            changed = db.update("update admin_factors set ciphertext=?,recovery_hash=?,last_step=? where principal_id=? and recovery_hash=?",
                    transform(id,secret,true),digest(p.recovery),matched,id,p.previous);
        if (changed != 1) throw denied();
        return null;
    }
}
