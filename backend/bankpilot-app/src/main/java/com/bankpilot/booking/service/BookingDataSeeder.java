package com.bankpilot.booking.service;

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
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds demo branches, officers and bookable slots at start-up; does nothing when branches already exist.
 * Slots are generated relative to the current date: hourly 10:00 to 16:00 UTC on each of the next 7 days,
 * starting tomorrow, so seeded slots are never in the past.
 */
@Component
public class BookingDataSeeder implements ApplicationRunner {

    private static final int SLOT_DAYS = 7;
    private static final int FIRST_SLOT_HOUR = 10;
    private static final int LAST_SLOT_HOUR = 16;

    private final BranchRepository branchRepository;
    private final OfficerRepository officerRepository;
    private final OfficerSlotRepository officerSlotRepository;
    private final Clock clock;

    @Autowired
    public BookingDataSeeder(BranchRepository branchRepository, OfficerRepository officerRepository,
            OfficerSlotRepository officerSlotRepository, Clock clock) {
        this.branchRepository = branchRepository;
        this.officerRepository = officerRepository;
        this.officerSlotRepository = officerSlotRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (branchRepository.count() > 0) {
            return;
        }
        branchRepository.saveAll(List.of(
                branch("BR-001", "BankPilot MG Road Branch", LocationType.BRANCH, "12 MG Road, Bengaluru",
                        "560001", 12.9756, 77.6050, "Mon-Sat 10:00-16:00",
                        "Home Loans", "Personal Loans", "Business Loans"),
                branch("BR-002", "BankPilot Koramangala Branch", LocationType.BRANCH,
                        "80 Feet Road, Koramangala, Bengaluru", "560034", 12.9352, 77.6245,
                        "Mon-Sat 10:00-16:00", "Vehicle Loans", "Education Loans", "Personal Loans"),
                branch("BR-003", "BankPilot Indiranagar ATM", LocationType.ATM,
                        "100 Feet Road, Indiranagar, Bengaluru", "560038", 12.9784, 77.6408, "24x7",
                        "Cash Withdrawal", "Cash Deposit"),
                branch("BR-004", "BankPilot Whitefield Partner Office", LocationType.PARTNER_OFFICE,
                        "ITPL Main Road, Whitefield, Bengaluru", "560066", 12.9698, 77.7500,
                        "Mon-Fri 09:30-17:30", "Loan Enquiries", "Document Collection"),
                branch("BR-005", "BankPilot Fort Branch", LocationType.BRANCH, "21 Fort, Mumbai", "400001",
                        18.9322, 72.8347, "Mon-Sat 10:00-16:00",
                        "Home Loans", "Business Loans", "Vehicle Loans", "Education Loans")));

        List<Officer> officers = List.of(
                officer("OFF-101", "Rahul Mehta", OfficerRole.LOAN_OFFICER, "BR-001",
                        "rahul.mehta@bankpilot.example.com", "+918012345678",
                        ProductCategory.HOME, ProductCategory.PERSONAL),
                officer("OFF-102", "Priya Nair", OfficerRole.RELATIONSHIP_MANAGER, "BR-001",
                        "priya.nair@bankpilot.example.com", "+918012345679",
                        ProductCategory.PERSONAL, ProductCategory.EDUCATION),
                officer("OFF-103", "Arjun Rao", OfficerRole.LOAN_OFFICER, "BR-002",
                        "arjun.rao@bankpilot.example.com", "+918012345680",
                        ProductCategory.BUSINESS, ProductCategory.VEHICLE),
                officer("OFF-104", "Sneha Iyer", OfficerRole.RELATIONSHIP_MANAGER, "BR-002",
                        "sneha.iyer@bankpilot.example.com", "+918012345681",
                        ProductCategory.HOME, ProductCategory.BUSINESS),
                officer("OFF-105", "Vikram Shah", OfficerRole.LOAN_OFFICER, "BR-005",
                        "vikram.shah@bankpilot.example.com", "+912212345678",
                        ProductCategory.VEHICLE, ProductCategory.EDUCATION),
                officer("OFF-106", "Anita Desai", OfficerRole.RELATIONSHIP_MANAGER, "BR-005",
                        "anita.desai@bankpilot.example.com", "+912212345679",
                        ProductCategory.HOME, ProductCategory.PERSONAL, ProductCategory.BUSINESS));
        officerRepository.saveAll(officers);
        officerSlotRepository.saveAll(slotsFor(officers));
    }

    private List<OfficerSlot> slotsFor(List<Officer> officers) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        List<OfficerSlot> slots = new ArrayList<>();
        for (Officer officer : officers) {
            for (int day = 1; day <= SLOT_DAYS; day++) {
                for (int hour = FIRST_SLOT_HOUR; hour <= LAST_SLOT_HOUR; hour++) {
                    slots.add(new OfficerSlot(officer.getOfficerId(),
                            today.plusDays(day).atTime(LocalTime.of(hour, 0)).toInstant(ZoneOffset.UTC)));
                }
            }
        }
        return slots;
    }

    private static Branch branch(String id, String name, LocationType type, String address, String pinCode,
            double latitude, double longitude, String workingHours, String... services) {
        Branch branch = new Branch();
        branch.setBranchId(id);
        branch.setName(name);
        branch.setLocationType(type);
        branch.setAddress(address);
        branch.setPinCode(pinCode);
        branch.setLatitude(latitude);
        branch.setLongitude(longitude);
        branch.setWorkingHours(workingHours);
        branch.setServices(new ArrayList<>(List.of(services)));
        return branch;
    }

    private static Officer officer(String id, String name, OfficerRole role, String branchId, String email,
            String phone, ProductCategory... specializations) {
        Officer officer = new Officer();
        officer.setOfficerId(id);
        officer.setName(name);
        officer.setRole(role);
        officer.setBranchId(branchId);
        officer.setEmail(email);
        officer.setPhone(phone);
        officer.setSpecializations(new ArrayList<>(List.of(specializations)));
        return officer;
    }
}
