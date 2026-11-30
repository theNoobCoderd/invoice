package org.example.account;
import org.example.security.Identity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api")
public class AccountController {
    private final AccountService service;
    public AccountController(AccountService service) { this.service = service; }
    @GetMapping("/account")
    public AccountApi.AccountView account(@AuthenticationPrincipal Jwt jwt) {
        return service.account(Identity.user(jwt));
    }
}
