package com.assurance.service;

import com.assurance.entity.BaseEntity;
import com.assurance.entity.Carburant;
import com.assurance.entity.TarifUsage;
import com.assurance.entity.Usage;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class UsageTariffOverlap {
    private UsageTariffOverlap() {
    }

    public static boolean sameCriteria(TarifUsage first, TarifUsage second) {
        return Objects.equals(id(first.getCategorieTransport()), id(second.getCategorieTransport()))
                && Objects.equals(id(first.getSousClasse()), id(second.getSousClasse()))
                && fuelIds(first).equals(fuelIds(second))
                && sameAmount(first.getPuissanceFiscaleMin(), second.getPuissanceFiscaleMin())
                && sameAmount(first.getPuissanceFiscaleMax(), second.getPuissanceFiscaleMax())
                && sameAmount(first.getNombrePlacesMin(), second.getNombrePlacesMin())
                && sameAmount(first.getNombrePlacesMax(), second.getNombrePlacesMax())
                && sameAmount(first.getPtcMin(), second.getPtcMin())
                && sameAmount(first.getPtcMax(), second.getPtcMax());
    }

    public static boolean conflicts(TarifUsage first, TarifUsage second) {
        if (!criteriaOverlap(first, second)) {
            return false;
        }
        if (first.getPrimeNette() != null || second.getPrimeNette() != null) {
            return true;
        }
        return first.getTarifsCompagnies().stream().anyMatch(a -> second.getTarifsCompagnies().stream().anyMatch(b ->
                a.getCompagnie().getId().equals(b.getCompagnie().getId())
                        && (a.getDateFin() == null || !a.getDateFin().isBefore(b.getDateDebut()))
                        && (b.getDateFin() == null || !b.getDateFin().isBefore(a.getDateDebut()))));
    }

    private static boolean criteriaOverlap(TarifUsage first, TarifUsage second) {
        Usage usage = first.getUsage();
        if (Boolean.TRUE.equals(usage.getByPtc())
                && !rangesOverlap(first.getPtcMin(), first.getPtcMax(), second.getPtcMin(), second.getPtcMax())) {
            return false;
        }
        if ("REMORQUE".equalsIgnoreCase(usage.getCode())) {
            return true;
        }
        Long firstCategory = id(first.getCategorieTransport());
        Long secondCategory = id(second.getCategorieTransport());
        boolean categoriesOverlap = Objects.equals(firstCategory, secondCategory)
                || (!Boolean.TRUE.equals(usage.getByCategorieTransport()) && (firstCategory == null || secondCategory == null));
        return categoriesOverlap
                && (!Boolean.TRUE.equals(usage.getBySousClasse()) || (first.getSousClasse() != null
                        && Objects.equals(id(first.getSousClasse()), id(second.getSousClasse()))))
                && (!Boolean.TRUE.equals(usage.getByCarburant()) || fuelsOverlap(first.getCarburants(), second.getCarburants()))
                && (!Boolean.TRUE.equals(usage.getByPuissanceFiscale()) || rangesOverlap(
                        first.getPuissanceFiscaleMin(), first.getPuissanceFiscaleMax(),
                        second.getPuissanceFiscaleMin(), second.getPuissanceFiscaleMax()))
                && (!Boolean.TRUE.equals(usage.getByPrime()) || rangesOverlap(
                        first.getNombrePlacesMin(), first.getNombrePlacesMax(),
                        second.getNombrePlacesMin(), second.getNombrePlacesMax()));
    }

    private static boolean rangesOverlap(BigDecimal min1, BigDecimal max1, BigDecimal min2, BigDecimal max2) {
        return (max1 == null || min2 == null || max1.compareTo(min2) >= 0)
                && (max2 == null || min1 == null || max2.compareTo(min1) >= 0);
    }

    private static boolean fuelsOverlap(Set<Carburant> first, Set<Carburant> second) {
        if (first.isEmpty() || second.isEmpty()) {
            return true;
        }
        Set<String> firstNames = fuelNames(first).collect(Collectors.toSet());
        return fuelNames(second).anyMatch(firstNames::contains);
    }

    private static Stream<String> fuelNames(Set<Carburant> fuels) {
        return fuels.stream().flatMap(fuel -> Stream.of(fuel.getCode(), fuel.getLibelle()))
                .filter(Objects::nonNull).map(value -> value.trim().toLowerCase(Locale.ROOT));
    }

    private static Set<Long> fuelIds(TarifUsage tarif) {
        return tarif.getCarburants().stream().map(Carburant::getId).collect(Collectors.toSet());
    }

    private static Long id(BaseEntity value) {
        return value == null ? null : value.getId();
    }

    private static boolean sameAmount(BigDecimal first, BigDecimal second) {
        return first == null || second == null ? first == second : first.compareTo(second) == 0;
    }
}
