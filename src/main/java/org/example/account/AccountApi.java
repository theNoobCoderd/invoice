package org.example.account;

import java.util.List;
import org.example.shop.ShopApi;

public final class AccountApi {
    private AccountApi() {}

    public record AccountView(boolean platformAdmin, List<ShopApi.ShopView> shops) {}
}
