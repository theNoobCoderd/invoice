package org.example.sale;

import org.example.menu.MenuService;
import org.example.shop.ShopAccess;
import static org.example.common.ApiException.problem;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SalesService {
    static final ZoneOffset SHOP_ZONE = ZoneOffset.ofHours(4);
    private final ShopAccess access;
    private final MenuService menu;
    private final SaleRepository sales;
    private final Clock clock;

    public SalesService(ShopAccess access, MenuService menu, SaleRepository sales, Clock clock) {
        this.access = access;
        this.menu = menu;
        this.sales = sales;
        this.clock = clock;
    }

    public SaleApi.SaleView createSale(UUID user, UUID selectedShop, SaleApi.SaleWrite input) {
        UUID shop = access.lockForMember(user, selectedShop);
        String hash = hash(input);
        Optional<Sale> existing = sales.findByShopIdAndRequestId(shop, input.requestId());
        if (existing.isPresent()) {
            if (!existing.get().requestHash.equals(hash)) {
                throw problem(HttpStatus.CONFLICT, "REQUEST_REUSED", "This save identifier belongs to a different sale.");
            }
            return saleView(existing.get());
        }
        Sale sale = new Sale();
        sale.id = UUID.randomUUID();
        sale.shopId = shop;
        sale.createdBy = user;
        sale.createdAt = clock.instant();
        sale.requestId = input.requestId();
        sale.requestHash = hash;
        sale.total = new BigDecimal("0.00");
        Set<UUID> seen = new HashSet<>();
        for (SaleApi.LineWrite inputLine : input.lines()) {
            if (!seen.add(inputLine.itemId())) {
                throw problem(HttpStatus.BAD_REQUEST, "DUPLICATE_ITEM", "Combine quantities for each menu item.");
            }
            MenuService.Snapshot item = menu.snapshot(inputLine.itemId(), shop);
            if (!item.active() || item.version() != inputLine.version()) {
                throw problem(HttpStatus.CONFLICT, "STALE_MENU", "Menu changed. Refresh and review your basket before saving.");
            }
            SaleLine line = new SaleLine();
            line.id = UUID.randomUUID();
            line.sale = sale;
            line.itemId = item.id();
            line.itemName = item.name();
            line.unitPrice = item.price();
            line.quantity = inputLine.quantity();
            line.lineTotal = item.price().multiply(BigDecimal.valueOf(line.quantity)).setScale(2);
            sale.lines.add(line);
            sale.total = sale.total.add(line.lineTotal);
        }
        return saleView(sales.saveAndFlush(sale));
    }

    private String hash(SaleApi.SaleWrite input) {
        String canonical = input.lines().stream()
                .sorted(Comparator.comparing(line -> line.itemId().toString()))
                .map(line -> line.itemId() + ":" + line.quantity() + ":" + line.version())
                .reduce("", (a, b) -> a + b + ";");
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    @Transactional(readOnly = true)
    public SaleApi.DayView day(UUID user, UUID selectedShop, LocalDate requested) {
        UUID shop = access.requireMember(user, selectedShop);
        LocalDate date = requested == null ? LocalDate.now(clock.withZone(SHOP_ZONE)) : requested;
        List<Sale> records = sales.findByShopIdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDescIdDesc(
                shop, date.atStartOfDay().toInstant(SHOP_ZONE), date.plusDays(1).atStartOfDay().toInstant(SHOP_ZONE));
        BigDecimal total = records.stream().filter(s -> s.status.equals("COMPLETED"))
                .map(s -> s.total).reduce(new BigDecimal("0.00"), BigDecimal::add);
        return new SaleApi.DayView(date, total.toPlainString(),
                records.stream().filter(s -> s.status.equals("COMPLETED")).count(),
                records.stream().map(this::saleView).toList());
    }

    @Transactional(readOnly = true)
    public SaleApi.SaleView sale(UUID user, UUID shop, UUID id) {
        return saleView(findSale(id, access.requireMember(user, shop)));
    }

    public SaleApi.SaleView voidSale(UUID user, UUID shop, UUID id, SaleApi.VoidWrite input) {
        Sale sale = findSale(id, access.lockForMember(user, shop));
        if (!sale.status.equals("VOIDED")) {
            sale.status = "VOIDED";
            sale.voidReason = input.reason().strip();
            sale.voidedAt = clock.instant();
            sale.voidedBy = user;
        } else if (!sale.voidReason.equals(input.reason().strip())) {
            throw problem(HttpStatus.CONFLICT, "ALREADY_VOIDED", "Sale was already voided with a different reason.");
        }
        return saleView(sales.saveAndFlush(sale));
    }

    private Sale findSale(UUID id, UUID shop) {
        return sales.findByIdAndShopId(id, shop).orElseThrow(() ->
                problem(HttpStatus.NOT_FOUND, "SALE_NOT_FOUND", "Sale not found."));
    }

    private SaleApi.SaleView saleView(Sale sale) {
        return new SaleApi.SaleView(sale.id, sale.createdAt, sale.total.toPlainString(), sale.status,
                sale.lines.stream().map(line -> new SaleApi.LineView(line.itemId, line.itemName,
                        line.unitPrice.toPlainString(), line.quantity, line.lineTotal.toPlainString())).toList(),
                sale.voidReason, sale.voidedAt);
    }

}
