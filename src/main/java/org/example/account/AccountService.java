package org.example.account;

import java.util.List;
import java.util.UUID;
import org.example.admin.PlatformAccess;
import org.example.shop.ShopApi;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    private final JdbcTemplate db;
    private final PlatformAccess access;

    public AccountService(JdbcTemplate db, PlatformAccess access) {
        this.db = db;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public AccountApi.AccountView account(UUID user) {
        List<ShopApi.ShopView> assigned = db.query("""
                SELECT s.id, s.name, s.currency, s.timezone FROM sales_book.shop s
                JOIN sales_book.membership m ON m.shop_id = s.id
                WHERE m.user_id = ? ORDER BY s.name, s.id
                """, (rs, row) -> new ShopApi.ShopView(rs.getObject("id", UUID.class), rs.getString("name"),
                rs.getString("currency"), rs.getString("timezone")), user);
        return new AccountApi.AccountView(access.isAdmin(user), assigned);
    }
}
