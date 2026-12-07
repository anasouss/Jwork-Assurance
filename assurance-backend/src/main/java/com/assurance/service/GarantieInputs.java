package com.assurance.service;

import com.assurance.dto.request.CreateContratRequest.GarantieInput;
import com.assurance.exception.BadRequestException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class GarantieInputs {
    private GarantieInputs() {
    }

    static List<GarantieInput> unique(List<GarantieInput> inputs, ObjectMapper mapper) {
        return uniqueForTarget(inputs, null, null, mapper);
    }

    static List<GarantieInput> uniqueForTarget(
            List<GarantieInput> inputs, Integer vehicle, Integer trailer, ObjectMapper mapper
    ) {
        List<GarantieInput> unique = new ArrayList<>();
        if (inputs == null) {
            return unique;
        }
        boolean scoped = vehicle != null || trailer != null;
        Map<Key, GarantieInput> seen = new LinkedHashMap<>();
        for (GarantieInput input : inputs) {
            if (input == null || input.getGarantieId() == null) {
                unique.add(input);
                continue;
            }
            Key key = new Key(input.getGarantieId(), scoped ? vehicle : input.getVehiculeIndex(),
                    scoped ? trailer : input.getRemorqueIndex(), input.getClientId());
            GarantieInput previous = seen.putIfAbsent(key, input);
            if (previous == null) {
                unique.add(input);
            } else if (!snapshot(mapper, previous, scoped).equals(snapshot(mapper, input, scoped))) {
                throw new BadRequestException("La garantie " + input.getGarantieId()
                        + " est presente plusieurs fois avec des valeurs differentes pour la meme cible.");
            }
        }
        return unique;
    }

    private static ObjectNode snapshot(ObjectMapper mapper, GarantieInput input, boolean scoped) {
        ObjectNode snapshot = mapper.valueToTree(input);
        if (scoped) {
            snapshot.remove(List.of("vehiculeIndex", "remorqueIndex"));
        }
        return snapshot;
    }

    private record Key(Long garantieId, Integer vehiculeIndex, Integer remorqueIndex, Long clientId) {
    }
}
