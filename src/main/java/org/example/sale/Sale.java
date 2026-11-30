package org.example.sale;


import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "sale", schema = "sales_book")
public class Sale {
    @Id UUID id;
    @Column(name = "shop_id", nullable = false) UUID shopId;
    @Column(name = "created_by", nullable = false) UUID createdBy;
    @Column(name = "created_at", nullable = false) Instant createdAt;
    @Column(nullable = false, precision = 19, scale = 2) BigDecimal total;
    @Column(name = "request_id", nullable = false) UUID requestId;
    @Column(name = "request_hash", nullable = false, length = 64) String requestHash;
    @Column(nullable = false, length = 12) String status = "COMPLETED";
    @Column(name = "void_reason", length = 500) String voidReason;
    @Column(name = "voided_by") UUID voidedBy;
    @Column(name = "voided_at") Instant voidedAt;
    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL)
    @OrderBy("itemName ASC, id ASC")
    List<SaleLine> lines = new ArrayList<>();
    protected Sale() {}
}
