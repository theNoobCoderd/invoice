package org.example.shop;


import java.io.Serializable;
import java.util.UUID;

public record MembershipId(UUID userId, UUID shopId) implements Serializable {}
