package org.example.shop;


import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "shop", schema = "sales_book")
public class Shop {
    @Id UUID id;
    @Column(nullable = false, length = 120) String name;
    @Column(nullable = false, length = 3) String currency = "MUR";
    @Column(nullable = false, length = 10) String timezone = "+04:00";
    protected Shop() {}
}
