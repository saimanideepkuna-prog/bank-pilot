package com.bankpilot.booking.service;

import com.bankpilot.booking.dto.OfficerResponse;
import com.bankpilot.booking.entity.Branch;
import com.bankpilot.booking.entity.Officer;
import com.bankpilot.booking.entity.OfficerSlot;
import com.bankpilot.booking.entity.ProductCategory;
import com.bankpilot.booking.repository.BranchRepository;
import com.bankpilot.booking.repository.OfficerRepository;
import com.bankpilot.booking.repository.OfficerSlotRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OfficerServiceImpl implements OfficerService {

    private final OfficerRepository officerRepository;
    private final BranchRepository branchRepository;
    private final OfficerSlotRepository officerSlotRepository;
    private final Clock clock;

    public OfficerServiceImpl(OfficerRepository officerRepository, BranchRepository branchRepository,
            OfficerSlotRepository officerSlotRepository, Clock clock) {
        this.officerRepository = officerRepository;
        this.branchRepository = branchRepository;
        this.officerSlotRepository = officerSlotRepository;
        this.clock = clock;
    }

    @Override
    public List<OfficerResponse> list(ProductCategory productCategory, String branchId) {
        boolean hasBranch = branchId != null && !branchId.isBlank();
        List<Officer> officers = (hasBranch
                ? officerRepository.findByBranchIdOrderByOfficerIdAsc(branchId.trim())
                : officerRepository.findAllByOrderByOfficerIdAsc()).stream()
                .filter(officer -> productCategory == null || officer.getSpecializations().contains(productCategory))
                .toList();
        if (officers.isEmpty()) {
            return List.of();
        }

        Map<String, String> branchNames = branchRepository
                .findAllById(officers.stream().map(Officer::getBranchId).distinct().toList()).stream()
                .collect(Collectors.toMap(Branch::getBranchId, Branch::getName));
        List<String> officerIds = officers.stream().map(Officer::getOfficerId).toList();
        Map<String, List<Instant>> slots = new HashMap<>();
        for (OfficerSlot slot : officerSlotRepository.findAvailable(officerIds, Instant.now(clock))) {
            slots.computeIfAbsent(slot.getOfficerId(), id -> new ArrayList<>()).add(slot.getSlotStart());
        }

        return officers.stream()
                .map(officer -> new OfficerResponse(officer.getOfficerId(), officer.getName(), officer.getRole(),
                        List.copyOf(officer.getSpecializations()), officer.getBranchId(),
                        branchNames.get(officer.getBranchId()), officer.getEmail(), officer.getPhone(),
                        slots.getOrDefault(officer.getOfficerId(), List.of())))
                .toList();
    }
}
