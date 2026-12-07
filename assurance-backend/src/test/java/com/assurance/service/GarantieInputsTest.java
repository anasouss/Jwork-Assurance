package com.assurance.service;

import com.assurance.dto.request.CreateContratRequest.GarantieInput;
import com.assurance.exception.BadRequestException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GarantieInputsTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void collapsesIdenticalRowsWithoutMergingDifferentFleetTargets() {
        GarantieInput vehicle = input(0, null, "6707.25");
        GarantieInput otherVehicle = input(1, null, "6707.25");
        GarantieInput trailer = input(null, 0, "0");
        assertThat(GarantieInputs.unique(
                List.of(vehicle, input(0, null, "6707.250"), otherVehicle, trailer), mapper))
                .containsExactly(vehicle, otherVehicle, trailer);
    }

    @Test
    void rejectsConflictingRowsForTheSameTarget() {
        assertThatThrownBy(() -> GarantieInputs.unique(
                List.of(input(0, null, "100"), input(0, null, "200")), mapper))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void usesTheEndpointTargetWhenSavingVehicleGuarantees() {
        GarantieInput first = input(0, null, "100");
        assertThat(GarantieInputs.uniqueForTarget(List.of(first, input(null, null, "100")), 3, null, mapper))
                .containsExactly(first);
    }

    private GarantieInput input(Integer vehicle, Integer trailer, String prime) {
        GarantieInput input = new GarantieInput();
        input.setGarantieId(1L);
        input.setVehiculeIndex(vehicle);
        input.setRemorqueIndex(trailer);
        input.setPrime(new BigDecimal(prime));
        return input;
    }
}
