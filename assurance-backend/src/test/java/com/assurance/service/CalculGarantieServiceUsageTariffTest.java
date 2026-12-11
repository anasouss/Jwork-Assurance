package com.assurance.service;

import com.assurance.entity.CompagnieAssurance;
import com.assurance.entity.Contrat;
import com.assurance.entity.Remorque;
import com.assurance.entity.TarifUsage;
import com.assurance.entity.TarifUsageCompagnie;
import com.assurance.entity.Usage;
import com.assurance.entity.Vehicule;
import com.assurance.exception.BadRequestException;
import com.assurance.repository.TarifUsageRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CalculGarantieServiceUsageTariffTest {
    @Mock
    private TarifUsageRepository repository;
    @Mock
    private TarifUsageAjustementService adjustments;
    @InjectMocks
    private CalculGarantieService service;

    private final LocalDate date = LocalDate.of(2027, 1, 1);

    @Test
    void doesNotFallbackToTheOnlyTariffWhenVehicleIsOutsideItsCriteria() {
        var usage = usage("A");
        var vehicle = Vehicule.builder().usage(usage).puissanceFiscale("9").dateEffet(date).build();
        when(repository.findByUsage_IdAndActifTrue(1L)).thenReturn(List.of(tariff(usage, 1, 6)));

        assertThat(service.calculerPrimeResponsabiliteCivile(null, vehicle, null, null)).isNull();
    }

    @Test
    void refusesAmbiguousExistingRowsInsteadOfDependingOnLookupOrder() {
        var usage = usage("A");
        var vehicle = Vehicule.builder().usage(usage).puissanceFiscale("5").dateEffet(date).build();
        var first = tariff(usage, 1, 6);
        var second = tariff(usage, 4, 9);
        when(repository.findByUsage_IdAndActifTrue(1L)).thenReturn(List.of(first, second), List.of(second, first));

        for (int attempt = 0; attempt < 2; attempt++) {
            assertThatThrownBy(() -> service.calculerPrimeResponsabiliteCivile(null, vehicle, null, null))
                    .isInstanceOf(BadRequestException.class).hasMessageContaining("Plusieurs tarifs RC");
        }
    }

    @Test
    void usesTheMatchingCompanyAndVehicleDateAndIncludesSeatsBeforeAdjustment() {
        var usage = usage("A");
        var vehicle = Vehicule.builder().usage(usage).puissanceFiscale("5").dateEffet(date).nombrePlaces("3").build();
        var company = CompagnieAssurance.builder().build();
        company.setId(9L);
        var contract = Contrat.builder().compagnieAssurance(company).dateEffet(date.minusMonths(1)).tauxRc(BigDecimal.ONE).build();
        var applicable = tariff(usage, 1, 6);
        var rate = new TarifUsageCompagnie();
        rate.setCompagnie(company);
        rate.setDateDebut(date);
        rate.setDateFin(date);
        rate.setPrimeNette(BigDecimal.valueOf(1000));
        rate.setPrimeParPlace(BigDecimal.valueOf(100));
        applicable.getTarifsCompagnies().add(rate);
        var notApplicable = tariff(usage, 4, 9);
        notApplicable.setPrimeNette(null);
        when(repository.findByUsage_IdAndActifTrue(1L)).thenReturn(List.of(notApplicable, applicable));
        when(adjustments.resolveMontantAjuste(applicable, date, BigDecimal.valueOf(1300), 9L))
                .thenReturn(BigDecimal.valueOf(1430));

        assertThat(service.calculerPrimeResponsabiliteCivile(contract, vehicle, null, null)).isEqualByComparingTo("1430");
    }

    @Test
    void doesNotFallbackToATrailerTariffOutsideThePtcBand() {
        var usage = usage("REMORQUE");
        usage.setByPtc(true);
        var trailer = Remorque.builder().usage(usage).ptc("15").dateEffet(date).build();
        var tariff = tariff(usage, 1, 6);
        tariff.setPtcMax(BigDecimal.TEN);
        when(repository.findByUsage_IdAndActifTrue(1L)).thenReturn(List.of(tariff));

        assertThat(service.calculerPrimeResponsabiliteCivile(null, null, trailer, null)).isNull();
    }

    private Usage usage(String code) {
        var usage = Usage.builder().code(code).byPuissanceFiscale(true).build();
        usage.setId(1L);
        return usage;
    }

    private TarifUsage tariff(Usage usage, int min, int max) {
        return TarifUsage.builder().usage(usage).puissanceFiscaleMin(BigDecimal.valueOf(min))
                .puissanceFiscaleMax(BigDecimal.valueOf(max)).primeNette(BigDecimal.valueOf(1840)).build();
    }
}
