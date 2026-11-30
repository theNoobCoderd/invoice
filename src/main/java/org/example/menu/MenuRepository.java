package org.example.menu;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;

interface MenuRepository extends JpaRepository<MenuItem, UUID> {
    List<MenuItem> findByShopIdOrderByNameAscIdAsc(UUID shopId);
    Optional<MenuItem> findByIdAndShopId(UUID id, UUID shopId);
}
