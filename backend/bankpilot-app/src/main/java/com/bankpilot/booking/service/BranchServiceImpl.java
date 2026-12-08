package com.bankpilot.booking.service;

import com.bankpilot.booking.dto.BranchResponse;
import com.bankpilot.booking.entity.Branch;
import com.bankpilot.booking.entity.LocationType;
import com.bankpilot.booking.exception.InvalidBookingRequestException;
import com.bankpilot.booking.repository.BranchRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BranchServiceImpl implements BranchService {

    private static final int PIN_PREFIX_LENGTH = 3;

    private final BranchRepository branchRepository;

    public BranchServiceImpl(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    @Override
    public List<BranchResponse> search(String pinCode, Double latitude, Double longitude, double radiusKm,
            LocationType locationType) {
        validateCoordinates(latitude, longitude);
        if (!(radiusKm > 0) || Double.isInfinite(radiusKm)) {
            throw new InvalidBookingRequestException("radiusKm must be greater than 0");
        }
        boolean hasPinCode = pinCode != null && !pinCode.isBlank();
        if (latitude == null && !hasPinCode) {
            throw new InvalidBookingRequestException("Provide pinCode or latitude and longitude");
        }

        Optional<double[]> origin = latitude != null
                ? Optional.of(new double[] {latitude, longitude})
                : originFromPinCode(pinCode.trim());
        if (origin.isEmpty()) {
            return List.of();
        }
        double originLat = origin.get()[0];
        double originLon = origin.get()[1];

        return branchRepository.findAll().stream()
                .map(branch -> new Located(branch,
                        GeoDistance.haversineKm(originLat, originLon, branch.getLatitude(), branch.getLongitude())))
                .filter(located -> located.distanceKm() <= radiusKm)
                .filter(located -> locationType == null || located.branch().getLocationType() == locationType)
                .map(located -> toResponse(located.branch(), GeoDistance.round2(located.distanceKm())))
                .sorted(Comparator.comparingDouble(BranchResponse::distanceKm)
                        .thenComparing(BranchResponse::branchId))
                .toList();
    }

    private static void validateCoordinates(Double latitude, Double longitude) {
        if ((latitude == null) != (longitude == null)) {
            throw new InvalidBookingRequestException("latitude and longitude must both be provided");
        }
        if (latitude == null) {
            return;
        }
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
            throw new InvalidBookingRequestException("latitude must be between -90 and 90");
        }
        if (!Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new InvalidBookingRequestException("longitude must be between -180 and 180");
        }
    }

    /** Centroid of the locations with this exact pin code, else of those sharing its first 3 characters. */
    private Optional<double[]> originFromPinCode(String pinCode) {
        List<Branch> matches = branchRepository.findByPinCode(pinCode);
        if (matches.isEmpty()) {
            String prefix = pinCode.substring(0, Math.min(PIN_PREFIX_LENGTH, pinCode.length()));
            matches = branchRepository.findByPinCodeStartingWith(prefix);
        }
        if (matches.isEmpty()) {
            return Optional.empty();
        }
        double lat = matches.stream().mapToDouble(Branch::getLatitude).average().orElseThrow();
        double lon = matches.stream().mapToDouble(Branch::getLongitude).average().orElseThrow();
        return Optional.of(new double[] {lat, lon});
    }

    private static BranchResponse toResponse(Branch branch, double distanceKm) {
        return new BranchResponse(branch.getBranchId(), branch.getName(), branch.getLocationType(),
                branch.getAddress(), branch.getPinCode(), branch.getLatitude(), branch.getLongitude(), distanceKm,
                branch.getWorkingHours(), List.copyOf(branch.getServices()));
    }

    private record Located(Branch branch, double distanceKm) {
    }
}
