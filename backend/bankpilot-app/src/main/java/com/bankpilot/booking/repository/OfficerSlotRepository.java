package com.bankpilot.booking.repository;

import com.bankpilot.booking.entity.OfficerSlot;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OfficerSlotRepository extends JpaRepository<OfficerSlot, UUID> {

    boolean existsByOfficerIdAndSlotStart(String officerId, Instant slotStart);

    /** Slots after {@code from} of the given officers that have no booking yet, in ascending order. */
    @Query("""
            select s from OfficerSlot s
            where s.officerId in :officerIds and s.slotStart > :from
              and not exists (select b.bookingId from Booking b
                              where b.officerId = s.officerId and b.slotStart = s.slotStart)
            order by s.slotStart asc
            """)
    List<OfficerSlot> findAvailable(@Param("officerIds") Collection<String> officerIds,
            @Param("from") Instant from);
}
