package org.example.shop;
import java.util.UUID;
import org.example.security.Identity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api")
public class ShopController {
    private final ShopAccess access;
    public ShopController(ShopAccess access) { this.access = access; }
    @GetMapping("/shop")
    public ShopApi.ShopView shop(@AuthenticationPrincipal Jwt jwt, @RequestHeader("X-Shop-Id") UUID shop) {
        return access.shop(Identity.user(jwt), shop);
    }
}
