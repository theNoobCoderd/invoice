package org.example.menu;


import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "menu_item", schema = "sales_book")
public class MenuItem {
    @Id UUID id;
    @Column(name = "shop_id", nullable = false) UUID shopId;
    @Column(nullable = false, length = 120) String name;
    @Column(nullable = false, precision = 19, scale = 2) BigDecimal price;
    @Column(nullable = false) boolean active;
    @Version long version;
    protected MenuItem() {}
}
