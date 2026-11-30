package org.example.menu;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public final class MenuApi {
    private MenuApi() {}
    public record MenuWrite(@NotBlank @Size(max = 120) String name,
                            @NotNull @DecimalMin("0.01") @DecimalMax("9999999.99")
                            @Digits(integer = 7, fraction = 2) BigDecimal price,
                            boolean active, @PositiveOrZero long version) {}
    public record MenuView(UUID id, String name, String price, boolean active, long version) {}
}
