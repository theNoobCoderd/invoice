package org.example.admin;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import static org.example.common.ApiException.problem;

@Service
public class PlatformAccess {
    private final JdbcTemplate db;

    public PlatformAccess(JdbcTemplate db) {
        this.db = db;
    }

    public boolean isAdmin(UUID user) {
        return Boolean.TRUE.equals(db.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM sales_book.platform_admin WHERE user_id = ?)", Boolean.class, user));
    }

    void requireAdmin(UUID user) {
        if (!isAdmin(user)) {
            throw problem(HttpStatus.FORBIDDEN, "ADMIN_REQUIRED", "Platform administrator access required.");
        }
    }
}
