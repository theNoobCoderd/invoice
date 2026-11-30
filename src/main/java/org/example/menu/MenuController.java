package org.example.menu;
import jakarta.validation.Valid;
import java.util.*;
import org.example.security.Identity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api")
public class MenuController {
    private final MenuService service;
    public MenuController(MenuService service) { this.service = service; }
    @GetMapping("/menu")
    public List<MenuApi.MenuView> menu(@AuthenticationPrincipal Jwt jwt, @RequestHeader("X-Shop-Id") UUID shop) {
        return service.menu(Identity.user(jwt), shop);
    }
    @PostMapping("/menu")
    public MenuApi.MenuView createItem(@AuthenticationPrincipal Jwt jwt, @RequestHeader("X-Shop-Id") UUID shop,
                                   @Valid @RequestBody MenuApi.MenuWrite input) {
        return service.createItem(Identity.user(jwt), shop, input);
    }
    @PutMapping("/menu/{id}")
    public MenuApi.MenuView updateItem(@AuthenticationPrincipal Jwt jwt, @RequestHeader("X-Shop-Id") UUID shop, @PathVariable UUID id,
                                   @Valid @RequestBody MenuApi.MenuWrite input) {
        return service.updateItem(Identity.user(jwt), shop, id, input);
    }
}
