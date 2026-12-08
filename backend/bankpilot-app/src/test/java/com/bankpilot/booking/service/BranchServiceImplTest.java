package com.bankpilot.booking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.bankpilot.booking.dto.BranchResponse;
import com.bankpilot.booking.entity.Branch;
import com.bankpilot.booking.entity.LocationType;
import com.bankpilot.booking.exception.InvalidBookingRequestException;
import com.bankpilot.booking.repository.BranchRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BranchServiceImplTest {

    private static final Branch MG_ROAD = branch("BR-001", LocationType.BRANCH, "560001", 12.9756, 77.6050);
    private static final Branch ATM = branch("BR-003", LocationType.ATM, "560038", 12.9784, 77.6408);
    private static final Branch MUMBAI = branch("BR-005", LocationType.BRANCH, "400001", 18.9322, 72.8347);

    @Mock
    private BranchRepository branchRepository;
    @InjectMocks
    private BranchServiceImpl service;

    private static Branch branch(String id, LocationType type, String pinCode, double lat, double lon) {
        Branch branch = new Branch();
        branch.setBranchId(id);
        branch.setName("Name " + id);
        branch.setLocationType(type);
        branch.setAddress("Address");
        branch.setPinCode(pinCode);
        branch.setLatitude(lat);
        branch.setLongitude(lon);
        branch.setServices(new ArrayList<>(List.of("Home Loans")));
        return branch;
    }

    @Test
    void coordinatesWinOverPinCodeAndResultsAreSortedWithinRadius() {
        when(branchRepository.findAll()).thenReturn(List.of(MUMBAI, ATM, MG_ROAD));

        List<BranchResponse> result = service.search("400001", 12.9756, 77.6050, 10, null);

        assertThat(result).extracting(BranchResponse::branchId).containsExactly("BR-001", "BR-003");
        assertThat(result.get(0).distanceKm()).isZero();
        assertThat(result.get(1).distanceKm()).isBetween(3.0, 5.0);
    }

    @Test
    void pinCodeFallsBackToThreeCharacterPrefixWhenNoExactMatch() {
        when(branchRepository.findByPinCode("560099")).thenReturn(List.of());
        when(branchRepository.findByPinCodeStartingWith("560")).thenReturn(List.of(MG_ROAD));
        when(branchRepository.findAll()).thenReturn(List.of(MG_ROAD, MUMBAI));

        List<BranchResponse> result = service.search(" 560099 ", null, null, 10, LocationType.BRANCH);

        assertThat(result).extracting(BranchResponse::branchId).containsExactly("BR-001");
    }

    @Test
    void unresolvablePinCodeReturnsEmptyList() {
        when(branchRepository.findByPinCode("1")).thenReturn(List.of());
        when(branchRepository.findByPinCodeStartingWith("1")).thenReturn(List.of());

        assertThat(service.search("1", null, null, 10, null)).isEmpty();
    }

    @Test
    void invalidInputIsRejected() {
        assertThatThrownBy(() -> service.search(null, null, null, 10, null))
                .isInstanceOf(InvalidBookingRequestException.class)
                .hasMessage("Provide pinCode or latitude and longitude");
        assertThatThrownBy(() -> service.search("  ", null, null, 10, null))
                .hasMessage("Provide pinCode or latitude and longitude");
        assertThatThrownBy(() -> service.search(null, 12.0, null, 10, null))
                .hasMessage("latitude and longitude must both be provided");
        assertThatThrownBy(() -> service.search(null, null, 77.0, 10, null))
                .hasMessage("latitude and longitude must both be provided");
        assertThatThrownBy(() -> service.search(null, -90.1, 77.0, 10, null))
                .hasMessage("latitude must be between -90 and 90");
        assertThatThrownBy(() -> service.search(null, 12.0, 180.1, 10, null))
                .hasMessage("longitude must be between -180 and 180");
        assertThatThrownBy(() -> service.search(null, Double.NaN, 77.0, 10, null))
                .hasMessage("latitude must be between -90 and 90");
        assertThatThrownBy(() -> service.search("560001", null, null, 0, null))
                .hasMessage("radiusKm must be greater than 0");
        assertThatThrownBy(() -> service.search("560001", null, null, Double.POSITIVE_INFINITY, null))
                .hasMessage("radiusKm must be greater than 0");
    }
}
