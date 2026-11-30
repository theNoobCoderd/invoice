package org.example.shop;


import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "membership", schema = "sales_book")
@IdClass(MembershipId.class)
public class Membership {
    @Id @Column(name = "user_id") UUID userId;
    @Id @Column(name = "shop_id", nullable = false) UUID shopId;
    protected Membership() {}
}
