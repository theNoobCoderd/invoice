package org.example.menu;

import java.math.BigDecimal;
import java.util.*;
import org.example.shop.ShopAccess;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static org.example.common.ApiException.problem;

@Service
@Transactional
public class MenuService {
    private final ShopAccess access;
    private final MenuRepository menu;

    public MenuService(ShopAccess access, MenuRepository menu) {
        this.access = access;
        this.menu = menu;
    }

    @Transactional(readOnly = true)
    public List<MenuApi.MenuView> menu(UUID user, UUID shop) {
        return menu.findByShopIdOrderByNameAscIdAsc(access.requireMember(user, shop)).stream().map(this::menuView).toList();
    }

    public MenuApi.MenuView createItem(UUID user, UUID selectedShop, MenuApi.MenuWrite input) {
        UUID shop = access.lockForMember(user, selectedShop);
        MenuItem item = new MenuItem();
        item.id = UUID.randomUUID();
        item.shopId = shop;
        updateFields(item, input);
        return menuView(menu.saveAndFlush(item));
    }

    public MenuApi.MenuView updateItem(UUID user, UUID shop, UUID id, MenuApi.MenuWrite input) {
        MenuItem item = item(id, access.lockForMember(user, shop));
        if (item.version != input.version()) {
            throw problem(HttpStatus.CONFLICT, "STALE_MENU", "Menu changed. Refresh and review the item.");
        }
        updateFields(item, input);
        return menuView(menu.saveAndFlush(item));
    }

    private void updateFields(MenuItem item, MenuApi.MenuWrite input) {
        item.name = input.name().strip();
        item.price = input.price().setScale(2);
        item.active = input.active();
    }

    private MenuItem item(UUID id, UUID shop) {
        return menu.findByIdAndShopId(id, shop).orElseThrow(() ->
                problem(HttpStatus.NOT_FOUND, "ITEM_NOT_FOUND", "Menu item not found."));
    }

    private MenuApi.MenuView menuView(MenuItem item) {
        return new MenuApi.MenuView(item.id, item.name, item.price.toPlainString(), item.active, item.version);
    }
    public record Snapshot(UUID id, String name, BigDecimal price, boolean active, long version) {}

    public Snapshot snapshot(UUID id, UUID shop) {
        MenuItem item = item(id, shop);
        return new Snapshot(item.id, item.name, item.price, item.active, item.version);
    }
}
