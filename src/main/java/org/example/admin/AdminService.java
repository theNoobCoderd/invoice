package org.example.admin;

import org.example.common.ApiException;
import org.example.shop.ShopApi;
import org.example.shop.ShopManagement;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AdminService {
    private final JdbcTemplate db;
    private final ShopManagement shops;
    private final PlatformAccess access;
    private final Clock clock;

    public AdminService(JdbcTemplate db, ShopManagement shops, PlatformAccess access, Clock clock) {
        this.db = db;
        this.shops = shops;
        this.access = access;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ShopApi.ShopView> allShops(UUID actor) {
        access.requireAdmin(actor);
        return shops.list();
    }

    public ShopApi.ShopView createShop(UUID actor, ShopApi.ShopWrite input) {
        access.requireAdmin(actor);
        ShopApi.ShopView shop = shops.create(input.name());
        audit(actor, "SHOP_CREATED", shop.id(), null, null, shop.name());
        return shop;
    }

    public ShopApi.ShopView renameShop(UUID actor, UUID id, ShopApi.ShopWrite input) {
        access.requireAdmin(actor);
        ShopManagement.RenameResult result = shops.rename(id, input.name());
        audit(actor, "SHOP_RENAMED", id, null, result.previousName(), result.shop().name());
        return result.shop();
    }

    @Transactional(readOnly = true)
    public List<ShopApi.MemberView> members(UUID actor, UUID shop) {
        access.requireAdmin(actor);
        if (!shops.exists(shop)) throw ApiException.problem(HttpStatus.NOT_FOUND, "SHOP_NOT_FOUND", "Shop not found.");
        return db.query("SELECT user_id FROM sales_book.membership WHERE shop_id = ? ORDER BY user_id",
                (rs, row) -> new ShopApi.MemberView(rs.getObject(1, UUID.class)), shop);
    }

    public ShopApi.MemberView addMember(UUID actor, UUID shop, UUID member) {
        access.requireAdmin(actor);
        shops.addMember(shop, member);
        audit(actor, "MEMBER_ADDED", shop, member, null, null);
        return new ShopApi.MemberView(member);
    }

    public void removeMember(UUID actor, UUID shop, UUID member) {
        access.requireAdmin(actor);
        shops.removeMember(shop, member);
        audit(actor, "MEMBER_REMOVED", shop, member, null, null);
    }

    private void audit(UUID actor, String action, UUID shop, UUID member, String oldValue, String newValue) {
        db.update("""
                INSERT INTO sales_book.admin_audit(id, actor_id, created_at, action, shop_id, member_id, old_value, new_value)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), actor, Timestamp.from(clock.instant()), action, shop, member, oldValue, newValue);
    }
}
