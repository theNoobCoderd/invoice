package org.example.sale;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class SaleApi {
    private SaleApi() {}
    public record LineWrite(@NotNull UUID itemId, @Min(1) @Max(999) int quantity,
                            @PositiveOrZero long version) {}
    public record SaleWrite(@NotNull UUID requestId,
                            @NotEmpty @Size(max = 100) List<@NotNull @Valid LineWrite> lines) {}
    public record VoidWrite(@NotBlank @Size(max = 500) String reason) {}
    public record LineView(UUID itemId, String name, String unitPrice, int quantity, String lineTotal) {}
    public record SaleView(UUID id, Instant createdAt, String total, String status, List<LineView> lines,
                           String voidReason, Instant voidedAt) {}
    public record DayView(LocalDate date, String total, long completedCount, List<SaleView> sales) {}
}
