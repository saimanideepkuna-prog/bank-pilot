package com.bankpilot.booking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class GeoDistanceTest {

    @Test
    void knownDistanceBengaluruToMumbaiIsAbout845Km() {
        double km = GeoDistance.haversineKm(12.9756, 77.6050, 18.9322, 72.8347);

        assertThat(km).isCloseTo(845, within(15.0));
    }

    @Test
    void samePointHasZeroDistance() {
        assertThat(GeoDistance.haversineKm(12.9756, 77.6050, 12.9756, 77.6050)).isZero();
    }

    @Test
    void roundsHalfUpToTwoDecimals() {
        assertThat(GeoDistance.round2(2.345)).isEqualTo(2.35);
        assertThat(GeoDistance.round2(2.344)).isEqualTo(2.34);
    }
}
