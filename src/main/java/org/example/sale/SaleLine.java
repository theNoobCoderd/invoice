package org.example.sale;


import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "sale_line", schema = "sales_book")
public class SaleLine {
    @Id UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sale_id") Sale sale;
    @Column(name = "item_id", nullable = false) UUID itemId;
    @Column(name = "item_name", nullable = false, length = 120) String itemName;
    @Column(name = "unit_price", nullable = false, precision = 19, scale = 2) BigDecimal unitPrice;
    @Column(nullable = false) int quantity;
    @Column(name = "line_total", nullable = false, precision = 19, scale = 2) BigDecimal lineTotal;
    protected SaleLine() {}
}
