package com.assurance.service;

import com.assurance.entity.Carburant;
import com.assurance.entity.CompagnieAssurance;
import com.assurance.entity.TarifUsage;
import com.assurance.entity.TarifUsageCompagnie;
import com.assurance.entity.Usage;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class UsageTariffOverlapTest {
    private final Usage usage = Usage.builder().code("A").byPuissanceFiscale(true).byCarburant(true).build();
    private final Carburant petrol = Carburant.builder().code("ESSENCE").libelle("Essence").build();
    private final Carburant diesel = Carburant.builder().code("DIESEL").libelle("Diesel").build();
    private final LocalDate january = LocalDate.of(2027, 1, 1);
    private final LocalDate february = january.plusMonths(1);

    @Test
    void rejectsOverlappingBandsWithACommonFuelAndSharedRate() {
        var shared = tariff(1, 6, Set.of(petrol, diesel), true);
        var scoped = tariff(6, 10, Set.of(diesel), false);
        companyRate(scoped, 1L, january, null);

        assertThat(UsageTariffOverlap.conflicts(shared, scoped)).isTrue();
        assertThat(UsageTariffOverlap.conflicts(shared, tariff(7, null, Set.of(diesel), true))).isFalse();
        assertThat(UsageTariffOverlap.conflicts(shared, tariff(6, 10, Set.of(), true))).isTrue();
        assertThat(UsageTariffOverlap.conflicts(tariff(1, 6, Set.of(petrol), true), scoped)).isFalse();
    }

    @Test
    void overlappingCriteriaCanBeUsedForDifferentCompaniesOrNonOverlappingDates() {
        var first = tariff(1, 6, Set.of(petrol), false);
        companyRate(first, 1L, january, february.minusDays(1));
        var second = tariff(4, 9, Set.of(petrol), false);
        companyRate(second, 2L, january, null);
        companyRate(second, 1L, february, null);

        assertThat(UsageTariffOverlap.conflicts(first, second)).isFalse();
        first.getTarifsCompagnies().iterator().next().setDateFin(february);
        assertThat(UsageTariffOverlap.conflicts(first, second)).isTrue();
    }

    @Test
    void trailerConflictsAreDeterminedByPtcRatherThanFuel() {
        usage.setCode("REMORQUE");
        usage.setByPtc(true);
        var first = tariff(1, 6, Set.of(petrol), true);
        var second = tariff(7, 9, Set.of(diesel), true);
        first.setPtcMax(BigDecimal.TEN);
        second.setPtcMin(BigDecimal.TEN);
        assertThat(UsageTariffOverlap.conflicts(first, second)).isTrue();
        second.setPtcMin(BigDecimal.valueOf(11));
        assertThat(UsageTariffOverlap.conflicts(first, second)).isFalse();
    }

    private TarifUsage tariff(int min, Integer max, Set<Carburant> fuels, boolean shared) {
        return TarifUsage.builder().usage(usage).carburants(fuels)
                .puissanceFiscaleMin(BigDecimal.valueOf(min))
                .puissanceFiscaleMax(max == null ? null : BigDecimal.valueOf(max))
                .primeNette(shared ? BigDecimal.valueOf(1840) : null)
                .build();
    }

    private void companyRate(TarifUsage tariff, Long id, LocalDate start, LocalDate end) {
        var company = CompagnieAssurance.builder().build();
        company.setId(id);
        var rate = new TarifUsageCompagnie();
        rate.setCompagnie(company);
        rate.setDateDebut(start);
        rate.setDateFin(end);
        rate.setPrimeNette(BigDecimal.valueOf(1800));
        tariff.getTarifsCompagnies().add(rate);
    }
}
