package org.example.sale;

import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;

interface SaleRepository extends JpaRepository<Sale, UUID> {
    @EntityGraph(attributePaths = "lines")
    Optional<Sale> findByShopIdAndRequestId(UUID shopId, UUID requestId);
    @EntityGraph(attributePaths = "lines")
    Optional<Sale> findByIdAndShopId(UUID id, UUID shopId);
    @EntityGraph(attributePaths = "lines")
    List<Sale> findByShopIdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDescIdDesc(
            UUID shopId, Instant start, Instant end);
}
