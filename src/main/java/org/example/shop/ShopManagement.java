package org.example.shop;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import static org.example.common.ApiException.problem;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ShopManagement {
    private final ShopRepository shops;
    private final MembershipRepository memberships;

    public ShopManagement(ShopRepository shops, MembershipRepository memberships) {
        this.shops = shops;
        this.memberships = memberships;
    }

    public List<ShopApi.ShopView> list() {
        return shops.findAll().stream().sorted(Comparator.comparing(s -> s.name))
                .map(ShopAccess::view).toList();
    }

    public ShopApi.ShopView create(String name) {
        Shop shop = new Shop();
        shop.id = UUID.randomUUID();
        shop.name = name.strip();
        return ShopAccess.view(shops.saveAndFlush(shop));
    }

    private Shop locked(UUID id) {
        return shops.lock(id).orElseThrow(() -> problem(HttpStatus.NOT_FOUND, "SHOP_NOT_FOUND", "Shop not found."));
    }

    public record RenameResult(String previousName, ShopApi.ShopView shop) {}

    public RenameResult rename(UUID id, String name) {
        Shop shop = locked(id);
        String previousName = shop.name;
        shop.name = name.strip();
        return new RenameResult(previousName, ShopAccess.view(shops.saveAndFlush(shop)));
    }

    public boolean exists(UUID id) {
        return shops.existsById(id);
    }

    public void addMember(UUID shop, UUID member) {
        locked(shop);
        MembershipId id = new MembershipId(member, shop);
        if (memberships.existsById(id)) throw problem(HttpStatus.CONFLICT, "ALREADY_MEMBER", "This UUID is already assigned to this shop.");
        Membership membership = new Membership();
        membership.userId = member;
        membership.shopId = shop;
        memberships.saveAndFlush(membership);
    }

    public void removeMember(UUID shop, UUID member) {
        locked(shop);
        MembershipId id = new MembershipId(member, shop);
        if (!memberships.existsById(id)) throw problem(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND", "This membership no longer exists.");
        memberships.deleteById(id);
        memberships.flush();
    }
}
