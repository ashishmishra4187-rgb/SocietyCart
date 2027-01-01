package com.societycart.config;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class LoginHistory {
    private final JdbcTemplate db;
    public LoginHistory(JdbcTemplate db) { this.db = db; }

    public void record(UUID id) {
        db.update("insert into sign_in_history(id, principal_id, happened_at) values(?,?,?)",
            UUID.randomUUID(), id, System.currentTimeMillis());
        db.update("delete from sign_in_history where principal_id=? and id not in " +
            "(select id from sign_in_history where principal_id=? order by happened_at desc, id desc limit 10)", id,id);
    }
    public List<Long> list(UUID id) {
        return db.queryForList("select happened_at from sign_in_history where principal_id=? order by happened_at desc limit 10",
                Long.class,id);
    }
}
