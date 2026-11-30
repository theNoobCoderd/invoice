package org.example.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class ShopApi {
    private ShopApi() {}
    public record ShopView(UUID id, String name, String currency, String timezone) {}
    public record ShopWrite(@NotBlank @Size(max = 120) String name) {}
    public record MemberWrite(@NotNull UUID userId) {}
    public record MemberView(UUID userId) {}
}
