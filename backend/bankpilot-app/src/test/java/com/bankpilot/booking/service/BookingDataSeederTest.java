package com.bankpilot.booking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bankpilot.booking.entity.Branch;
import com.bankpilot.booking.entity.LocationType;
import com.bankpilot.booking.entity.Officer;
import com.bankpilot.booking.entity.OfficerRole;
import com.bankpilot.booking.entity.OfficerSlot;
import com.bankpilot.booking.entity.ProductCategory;
import com.bankpilot.booking.repository.BranchRepository;
import com.bankpilot.booking.repository.OfficerRepository;
import com.bankpilot.booking.repository.OfficerSlotRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BookingDataSeederTest {

    private static final Instant NOW = Instant.parse("2026-12-08T09:30:00Z");

    @Mock
    private BranchRepository branchRepository;
    @Mock
    private OfficerRepository officerRepository;
    @Mock
    private OfficerSlotRepository officerSlotRepository;

    private BookingDataSeeder seeder() {
        return new BookingDataSeeder(branchRepository, officerRepository, officerSlotRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @SuppressWarnings("unchecked")
    void seedsBranchesOfficersAndFutureSlotsWhenEmpty() {
        when(branchRepository.count()).thenReturn(0L);
        ArgumentCaptor<List<Branch>> branches = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<Officer>> officers = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<OfficerSlot>> slots = ArgumentCaptor.forClass(List.class);

        seeder().run(null);

        verify(branchRepository).saveAll(branches.capture());
        verify(officerRepository).saveAll(officers.capture());
        verify(officerSlotRepository).saveAll(slots.capture());
        assertThat(branches.getValue()).extracting(Branch::getLocationType)
                .containsAll(List.of(LocationType.values()));
        assertThat(branches.getValue()).extracting(Branch::getBranchId).contains("BR-001");
        assertThat(officers.getValue()).extracting(Officer::getRole)
                .containsAll(List.of(OfficerRole.values()));
        assertThat(officers.getValue().stream().flatMap(officer -> officer.getSpecializations().stream()))
                .containsAll(List.of(ProductCategory.values()));
        assertThat(officers.getValue()).extracting(Officer::getOfficerId).contains("OFF-101");
        assertThat(slots.getValue()).hasSize(officers.getValue().size() * 7 * 7);
        assertThat(slots.getValue()).allSatisfy(slot -> assertThat(slot.getSlotStart()).isAfter(NOW));
        assertThat(slots.getValue()).extracting(OfficerSlot::getSlotStart)
                .contains(Instant.parse("2026-12-09T10:00:00Z"), Instant.parse("2026-12-15T16:00:00Z"));
    }

    @Test
    void doesNothingWhenBranchesAlreadyExist() {
        when(branchRepository.count()).thenReturn(5L);

        seeder().run(null);

        verify(branchRepository, never()).saveAll(anyIterable());
        verify(officerRepository, never()).saveAll(anyIterable());
        verify(officerSlotRepository, never()).saveAll(anyIterable());
    }
}
