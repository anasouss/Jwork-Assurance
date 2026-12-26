package com.assurance.service;

import com.assurance.dto.request.CreateContratRequest;
import com.assurance.entity.Contrat;
import com.assurance.entity.Garantie;
import com.assurance.entity.LigneGrilleTarifaire;
import com.assurance.entity.Remorque;
import com.assurance.entity.Vehicule;
import com.assurance.enums.ModeSaisieGarantieContrat;
import com.assurance.enums.ModeTarificationGarantie;
import com.assurance.enums.SourceValeurGarantie;
import com.assurance.enums.TypeGarantie;
import com.assurance.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContratRemorqueGuaranteeValueTest {
    @Mock
    private CalculGarantieService calculGarantieService;

    @InjectMocks
    private ContratService service;

    @ParameterizedTest
    @EnumSource(value = SourceValeurGarantie.class, names = {"VENALE", "NEUF", "GLACE"})
    void usesTrailerInsuredValueRegardlessOfTheConfiguredVehicleSource(SourceValeurGarantie source) {
        Contrat contrat = contract();
        Garantie garantie = guarantee(source);
        var input = new CreateContratRequest.GarantieInput();
        input.setSourceValeurSelectionnee(source.name());
        var ligne = new LigneGrilleTarifaire();
        var remorque = Remorque.builder().valeurAssuree(new BigDecimal("900000")).build();
        when(calculGarantieService.resolveProrata(contrat, null, remorque, garantie)).thenReturn(BigDecimal.ONE);
        when(calculGarantieService.calculerPrimeLigne(eq(ligne), eq(ModeTarificationGarantie.TAUX),
                any(BigDecimal.class), eq(BigDecimal.ONE), eq(true))).thenReturn(new BigDecimal("207.00"));

        SourceValeurGarantie selected = ReflectionTestUtils.invokeMethod(service, "resolveSourceValeurSelectionnee",
                contrat, garantie, input, ModeTarificationGarantie.TAUX, remorque);
        assertThat(selected).isEqualTo(SourceValeurGarantie.AUCUNE);
        Object montants = resolve(contrat, garantie, input, ligne, null, remorque, selected);

        BigDecimal capital = ReflectionTestUtils.invokeMethod(montants, "capital");
        assertThat(capital).isEqualByComparingTo("900000");
        verify(calculGarantieService).calculerPrimeLigne(ligne, ModeTarificationGarantie.TAUX,
                new BigDecimal("900000"), BigDecimal.ONE, true);
        ReflectionTestUtils.invokeMethod(service, "validateGarantieConfiguration", contrat, garantie, input,
                ModeTarificationGarantie.TAUX, selected, null, ligne, montants, remorque);
    }

    @Test
    void missingTrailerValueReportsInsuredValueRatherThanVehicleMarketValue() {
        assertThatThrownBy(() -> resolve(contract(), guarantee(SourceValeurGarantie.VENALE),
                new CreateContratRequest.GarantieInput(), new LigneGrilleTarifaire(), null,
                new Remorque(), SourceValeurGarantie.VENALE))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("une valeur assurée supérieure à zéro");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"AUCUNE", ""})
    void trailerWithoutVehicleSourceUsesItsInsuredValueEvenWhenManualEntryIsDisabled(String submittedSource) {
        Contrat contrat = contract();
        Garantie garantie = guarantee(SourceValeurGarantie.VENALE);
        garantie.setCode("DV");
        garantie.setSaisieManuelleAutorisee(false);
        var input = new CreateContratRequest.GarantieInput();
        input.setSourceValeurSelectionnee(submittedSource);
        var ligne = new LigneGrilleTarifaire();
        var remorque = Remorque.builder().valeurAssuree(new BigDecimal("900000")).build();

        SourceValeurGarantie source = ReflectionTestUtils.invokeMethod(service, "resolveSourceValeurSelectionnee",
                contrat, garantie, input, ModeTarificationGarantie.TAUX, remorque);
        assertThat(source).isEqualTo(SourceValeurGarantie.AUCUNE);
        Object montants = resolve(contrat, garantie, input, ligne, null, remorque, source);
        BigDecimal capital = ReflectionTestUtils.invokeMethod(montants, "capital");
        assertThat(capital).isEqualByComparingTo("900000");
        ReflectionTestUtils.invokeMethod(service, "validateGarantieConfiguration", contrat, garantie, input,
                ModeTarificationGarantie.TAUX, source, null, ligne, montants, remorque);
    }

    @Test
    void automaticTrailerPricingIgnoresAnArbitraryManualCapital() {
        Contrat contrat = contract();
        Garantie garantie = guarantee(SourceValeurGarantie.VENALE);
        garantie.setSaisieManuelleAutorisee(false);
        var input = new CreateContratRequest.GarantieInput();
        input.setCapital(new BigDecimal("1"));
        input.setSourceValeurSelectionnee("MANUEL");
        var ligne = new LigneGrilleTarifaire();
        var remorque = Remorque.builder().valeurAssuree(new BigDecimal("900000")).build();
        SourceValeurGarantie source = ReflectionTestUtils.invokeMethod(service, "resolveSourceValeurSelectionnee",
                contrat, garantie, input, ModeTarificationGarantie.TAUX, remorque);
        Object montants = resolve(contrat, garantie, input, ligne, null, remorque, source);

        assertThat(source).isEqualTo(SourceValeurGarantie.AUCUNE);
        assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(montants, "capital")).isEqualByComparingTo("900000");
        ReflectionTestUtils.invokeMethod(service, "validateGarantieConfiguration", contrat, garantie, input,
                ModeTarificationGarantie.TAUX, source, null, ligne, montants, remorque);
    }

    @Test
    void vehicleWithoutAValueSourceStillFailsValidation() {
        Contrat contrat = contract();
        Garantie garantie = guarantee(SourceValeurGarantie.VENALE);
        var input = new CreateContratRequest.GarantieInput();
        input.setSourceValeurSelectionnee("AUCUNE");
        var ligne = new LigneGrilleTarifaire();
        SourceValeurGarantie source = ReflectionTestUtils.invokeMethod(service, "resolveSourceValeurSelectionnee",
                contrat, garantie, input, ModeTarificationGarantie.TAUX, null);
        assertThat(source).isEqualTo(SourceValeurGarantie.AUCUNE);
        Object montants = resolve(contrat, garantie, input, ligne, new Vehicule(), null, source);

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "validateGarantieConfiguration",
                contrat, garantie, input, ModeTarificationGarantie.TAUX, source, null, ligne, montants, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("source de valeur est obligatoire");
    }

    @Test
    void preservesPreviouslyRecordedSourceValueWhenPricingIsManual() {
        Contrat contrat = contract();
        contrat.setModeSaisieGaranties(ModeSaisieGarantieContrat.MANUELLE_AVEC_PRIME_NETTE);
        contrat.setSaisiePrimeNette(true);
        var input = new CreateContratRequest.GarantieInput();
        input.setValeurVenale(new BigDecimal("800000"));
        Object montants = resolve(contrat, guarantee(SourceValeurGarantie.VENALE), input,
                new LigneGrilleTarifaire(), null,
                Remorque.builder().valeurAssuree(new BigDecimal("900000")).build(), SourceValeurGarantie.VENALE);

        BigDecimal capital = ReflectionTestUtils.invokeMethod(montants, "capital");
        assertThat(capital).isEqualByComparingTo("800000");
    }

    @Test
    void vehicleStillRequiresItsOwnMarketValue() {
        Contrat contrat = contract();
        Garantie garantie = guarantee(SourceValeurGarantie.VENALE);
        var input = new CreateContratRequest.GarantieInput();
        var ligne = new LigneGrilleTarifaire();
        Object montants = resolve(contrat, garantie, input, ligne, new Vehicule(), null, SourceValeurGarantie.VENALE);

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "validateGarantieConfiguration",
                contrat, garantie, input, ModeTarificationGarantie.TAUX, SourceValeurGarantie.VENALE,
                null, ligne, montants, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("valeur venale");
    }

    private Object resolve(Contrat contrat, Garantie garantie, CreateContratRequest.GarantieInput input,
            LigneGrilleTarifaire ligne, Vehicule vehicule, Remorque remorque, SourceValeurGarantie source) {
        return ReflectionTestUtils.invokeMethod(service, "resolveGarantieMontants", contrat, input,
                garantie, ligne, vehicule, remorque, null, null, ModeTarificationGarantie.TAUX, source,
                null, List.of());
    }

    private Contrat contract() {
        return Contrat.builder().modeSaisieGaranties(ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE).build();
    }

    private Garantie guarantee(SourceValeurGarantie source) {
        return Garantie.builder().code("V").typeGarantie(TypeGarantie.VEHICULE).avecCapital(true)
                .modesAutorises(Set.of(ModeTarificationGarantie.TAUX))
                .sourcesValeurAutorisees(Set.of(source)).sourceValeurParDefaut(source).build();
    }
}
