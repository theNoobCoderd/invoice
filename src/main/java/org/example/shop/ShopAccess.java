package org.example.shop;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import static org.example.common.ApiException.problem;

@Service
public class ShopAccess {
    private final ShopRepository shops;
    private final MembershipRepository memberships;

    public ShopAccess(ShopRepository shops, MembershipRepository memberships) {
        this.shops = shops;
        this.memberships = memberships;
    }

    public UUID requireMember(UUID user, UUID shop) {
        if (!memberships.existsById(new MembershipId(user, shop))) {
            throw problem(HttpStatus.FORBIDDEN, "NO_SHOP", "This account is not assigned to this shop.");
        }
        return shop;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public UUID lockForMember(UUID user, UUID shop) {
        shops.lock(shop).orElseThrow(() -> problem(HttpStatus.FORBIDDEN, "NO_SHOP", "Shop unavailable."));
        return requireMember(user, shop);
    }

    @Transactional(readOnly = true)
    public ShopApi.ShopView shop(UUID user, UUID id) {
        Shop shop = shops.findById(requireMember(user, id)).orElseThrow();
        return view(shop);
    }

    static ShopApi.ShopView view(Shop shop) {
        return new ShopApi.ShopView(shop.id, shop.name, shop.currency, shop.timezone);
    }
}
