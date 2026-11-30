package org.example.admin;
import org.example.security.Identity;
import org.example.shop.ShopApi;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AdminController {
    private final AdminService service;
    public AdminController(AdminService service) { this.service = service; }

    @GetMapping("/admin/shops")
    public List<ShopApi.ShopView> shops(@AuthenticationPrincipal Jwt jwt) {
        return service.allShops(Identity.user(jwt));
    }
    @PostMapping("/admin/shops")
    public ShopApi.ShopView create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ShopApi.ShopWrite input) {
        return service.createShop(Identity.user(jwt), input);
    }
    @PutMapping("/admin/shops/{shop}")
    public ShopApi.ShopView rename(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID shop,
                               @Valid @RequestBody ShopApi.ShopWrite input) {
        return service.renameShop(Identity.user(jwt), shop, input);
    }
    @GetMapping("/admin/shops/{shop}/members")
    public List<ShopApi.MemberView> members(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID shop) {
        return service.members(Identity.user(jwt), shop);
    }
    @PostMapping("/admin/shops/{shop}/members")
    public ShopApi.MemberView add(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID shop,
                              @Valid @RequestBody ShopApi.MemberWrite input) {
        return service.addMember(Identity.user(jwt), shop, input.userId());
    }
    @DeleteMapping("/admin/shops/{shop}/members/{member}")
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID shop, @PathVariable UUID member) {
        service.removeMember(Identity.user(jwt), shop, member);
    }
}
