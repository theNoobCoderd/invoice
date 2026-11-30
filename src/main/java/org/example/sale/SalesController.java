package org.example.sale;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import org.example.security.Identity;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api")
public class SalesController {
    private final SalesService service;
    public SalesController(SalesService service) { this.service = service; }
    @PostMapping("/sales")
    public SaleApi.SaleView createSale(@AuthenticationPrincipal Jwt jwt, @RequestHeader("X-Shop-Id") UUID shop,
                                   @Valid @RequestBody SaleApi.SaleWrite input) {
        return service.createSale(Identity.user(jwt), shop, input);
    }
    @GetMapping("/sales")
    public SaleApi.DayView day(@AuthenticationPrincipal Jwt jwt, @RequestHeader("X-Shop-Id") UUID shop,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.day(Identity.user(jwt), shop, date);
    }
    @GetMapping("/sales/{id}")
    public SaleApi.SaleView sale(@AuthenticationPrincipal Jwt jwt, @RequestHeader("X-Shop-Id") UUID shop, @PathVariable UUID id) {
        return service.sale(Identity.user(jwt), shop, id);
    }
    @PostMapping("/sales/{id}/void")
    public SaleApi.SaleView voidSale(@AuthenticationPrincipal Jwt jwt, @RequestHeader("X-Shop-Id") UUID shop, @PathVariable UUID id,
                                 @Valid @RequestBody SaleApi.VoidWrite input) {
        return service.voidSale(Identity.user(jwt), shop, id, input);
    }
}
