package org.example.shop;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;

interface MembershipRepository extends JpaRepository<Membership, MembershipId> {
    List<Membership> findByUserId(UUID userId);
}
