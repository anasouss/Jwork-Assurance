package com.assurance.service;

import com.assurance.dto.request.CreateContratRequest;
import com.assurance.dto.request.RecalculTarifsBrouillonRequest;
import com.assurance.dto.response.RecalculTarifsBrouillonResponse;
import com.assurance.entity.CompagnieAssurance;
import com.assurance.entity.Agence;
import com.assurance.entity.Contrat;
import com.assurance.entity.ContratGarantie;
import com.assurance.entity.FormuleGarantiePersonne;
import com.assurance.entity.Garantie;
import com.assurance.entity.GrilleTarifaire;
import com.assurance.entity.LigneGrilleTarifaire;
import com.assurance.entity.Remorque;
import com.assurance.entity.Usage;
import com.assurance.entity.Vehicule;
import com.assurance.enums.ModeTarificationGarantie;
import com.assurance.enums.SourceValeurGarantie;
import com.assurance.enums.TypeGarantie;
import com.assurance.enums.TypeContrat;
import com.assurance.enums.StatutContrat;
import com.assurance.enums.ModeSaisieGarantieContrat;
import com.assurance.exception.BadRequestException;
import com.assurance.exception.ResourceNotFoundException;
import com.assurance.repository.GrilleTarifaireRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.assurance.repository.FormuleGarantiePersonneRepository;
import com.assurance.repository.LigneGrilleTarifaireRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContratTariffRecalculationTest {
    @Mock
    private LigneGrilleTarifaireRepository lines;
    @Mock
    private FormuleGarantiePersonneRepository formulas;
    @Mock
    private GrilleTarifaireRepository grids;
    @InjectMocks
    private ContratService service;

    private Contrat contrat;
    private Garantie garantie;
    private Usage usage;
    private ContratGarantie saved;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "objectMapper", new ObjectMapper().findAndRegisterModules());
        var agence = new Agence();
        agence.setId(1L);
        var grid = new GrilleTarifaire();
        grid.setId(16L);
        contrat = Contrat.builder().agence(agence).grilleTarifaire(grid).build();
        garantie = Garantie.builder().code("V").typeGarantie(TypeGarantie.VEHICULE).build();
        garantie.setId(2L);
        usage = Usage.builder().code("C2").build();
        usage.setId(3L);
        saved = ContratGarantie.builder().contrat(contrat).garantie(garantie)
                .vehicule(Vehicule.builder().usage(usage).ptc("32").build())
                .modeSelectionne(ModeTarificationGarantie.TAUX).build();
        var previous = line(4L);
        previous.setActif(false);
        saved.setLigneGrilleTarifaire(previous);
    }

    @Test
    void pricesTrailerFromItsCurrentInsuredValueAndGridInsteadOfTheLegacySnapshot() {
        contrat.setModeSaisieGaranties(ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE);
        garantie.setCode("DV");
        garantie.setModesAutorises(Set.of(ModeTarificationGarantie.TAUX));
        garantie.setSourcesValeurAutorisees(Set.of(SourceValeurGarantie.NEUF, SourceValeurGarantie.VENALE));
        garantie.setAvecCapital(true);
        garantie.setAvecFranchise(true);
        garantie.setAvecFranchiseMinimale(true);
        var remorque = Remorque.builder().immatriculation("8851-07").ptc("32")
                .valeurAssuree(new BigDecimal("450000")).build();
        var gridLine = line(437L);
        gridLine.setTaux(new BigDecimal("0.1"));
        gridLine.setTauxFranchise(new BigDecimal("3"));
        gridLine.setFranchiseMinimale(new BigDecimal("1000"));
        var input = new CreateContratRequest.GarantieInput();
        input.setValeurAssuree(new BigDecimal("900000"));
        input.setValeurVenale(input.getValeurAssuree());
        input.setTaux(new BigDecimal("0.01"));
        input.setPrime(new BigDecimal("90"));
        input.setTauxFranchise(BigDecimal.ZERO);
        input.setFranchiseMinimale(BigDecimal.ZERO);
        ReflectionTestUtils.setField(service, "calculGarantieService",
                new CalculGarantieService(null, null, null, null, null, null));

        for (String legacySource : List.of("MANUEL", "VENALE")) {
            input.setSourceValeurSelectionnee(legacySource);
            SourceValeurGarantie source = ReflectionTestUtils.invokeMethod(service, "resolveSourceValeurSelectionnee",
                    contrat, garantie, input, ModeTarificationGarantie.TAUX, remorque);
            assertThat(source).isEqualTo(SourceValeurGarantie.AUCUNE);
            Object amounts = ReflectionTestUtils.invokeMethod(service, "resolveGarantieMontants", contrat, input,
                    garantie, gridLine, null, remorque, null, usage, ModeTarificationGarantie.TAUX, source, null, List.of());
            ReflectionTestUtils.invokeMethod(service, "validateGarantieConfiguration", contrat, garantie, input,
                    ModeTarificationGarantie.TAUX, source, null, gridLine, amounts, remorque);

            assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(amounts, "capital")).isEqualByComparingTo("450000");
            assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(amounts, "valeurVenale")).isNull();
            assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(amounts, "taux")).isEqualByComparingTo("0.1");
            assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(amounts, "prime")).isEqualByComparingTo("450");
            assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(amounts, "tauxFranchise")).isEqualByComparingTo("3");
            assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(amounts, "franchiseMinimale")).isEqualByComparingTo("1000");
        }
    }

    @Test
    void rebindsInactiveLineToTheUniqueEligibleLineInTheCurrentGrid() {
        var replacement = line(5L);
        when(lines.findAccessibleOptions(1L, 16L, 3L, 2L)).thenReturn(List.of(replacement));

        assertThat(input().getLigneGrilleTarifaireId()).isEqualTo(5L);
        assertThat(saved.getLigneGrilleTarifaire().getId()).isEqualTo(4L);
        verify(lines).findAccessibleOptions(1L, 16L, 3L, 2L);
    }

    @Test
    void rebindsLineFromADifferentGrid() {
        var oldGrid = new GrilleTarifaire();
        oldGrid.setId(9L);
        saved.getLigneGrilleTarifaire().setGrilleTarifaire(oldGrid);
        saved.getLigneGrilleTarifaire().setActif(true);
        when(lines.findAccessibleOptions(1L, 16L, 3L, 2L)).thenReturn(List.of(line(5L)));

        assertThat(input().getLigneGrilleTarifaireId()).isEqualTo(5L);
    }

    @Test
    void keepsAnExplicitSelectionThatIsStillEligible() {
        saved.getLigneGrilleTarifaire().setActif(true);
        when(lines.findAccessibleOptions(1L, 16L, 3L, 2L))
                .thenReturn(List.of(saved.getLigneGrilleTarifaire(), line(5L)));

        assertThat(input().getLigneGrilleTarifaireId()).isEqualTo(4L);
    }

    @Test
    void doesNotChooseArbitrarilyBetweenEquivalentCandidates() {
        when(lines.findAccessibleOptions(1L, 16L, 3L, 2L)).thenReturn(List.of(line(5L), line(6L)));
        assertThatThrownBy(this::input).isInstanceOf(BadRequestException.class).hasMessageContaining("Plusieurs lignes");
    }

    @Test
    void rejectsCandidatesThatDoNotMatchTheTargetCharacteristics() {
        var incompatible = line(5L);
        incompatible.setPtcMin(new BigDecimal("40"));
        when(lines.findAccessibleOptions(1L, 16L, 3L, 2L)).thenReturn(List.of(incompatible));
        assertThatThrownBy(this::input).isInstanceOf(BadRequestException.class).hasMessageContaining("Aucune ligne");
    }

    @Test
    void rebindsTrailerUsingItsOwnUsageAndPtc() {
        saved.setVehicule(null);
        saved.setRemorque(Remorque.builder().usage(usage).ptc("32").build());
        var incompatible = line(5L);
        incompatible.setPuissanceFiscaleMin(BigDecimal.ONE);
        var replacement = line(6L);
        replacement.setPtcMin(new BigDecimal("30"));
        replacement.setPtcMax(new BigDecimal("40"));
        when(lines.findAccessibleOptions(1L, 16L, 3L, 2L)).thenReturn(List.of(incompatible, replacement));
        assertThat(input().getLigneGrilleTarifaireId()).isEqualTo(6L);
    }

    @Test
    void preservesTheSelectedFixedCapitalRatherThanChangingCoverage() {
        saved.setModeSelectionne(ModeTarificationGarantie.CAPITAL);
        saved.getLigneGrilleTarifaire().setCapital(new BigDecimal("15000"));
        var wrongCapital = line(5L);
        wrongCapital.setModeTarification(ModeTarificationGarantie.CAPITAL);
        wrongCapital.setCapital(new BigDecimal("30000"));
        var replacement = line(6L);
        replacement.setModeTarification(ModeTarificationGarantie.CAPITAL);
        replacement.setCapital(new BigDecimal("15000"));
        when(lines.findAccessibleOptions(1L, 16L, 3L, 2L)).thenReturn(List.of(wrongCapital, replacement));
        assertThat(input().getLigneGrilleTarifaireId()).isEqualTo(6L);
    }

    @Test
    void rebindsPersonFormulaByItsExistingChoiceNotTheFirstAvailableFormula() {
        garantie.setTypeGarantie(TypeGarantie.PERSONNE);
        saved.setModeSelectionne(ModeTarificationGarantie.PROTECTION);
        var previous = FormuleGarantiePersonne.builder().formule("F1").actif(false).build();
        saved.setFormuleGarantiePersonne(previous);
        var replacement = FormuleGarantiePersonne.builder().formule("F1").usage(usage).build();
        replacement.setId(7L);
        var other = FormuleGarantiePersonne.builder().formule("F2").usage(usage).build();
        other.setId(8L);
        when(formulas.findAccessibleOptions(1L, 16L, 3L, 2L)).thenReturn(List.of(other, replacement));
        assertThat(input().getFormuleGarantiePersonneId()).isEqualTo(7L);
    }

    @Test
    void candidateContextPreservesTheSavedGridAndFleet() {
        var candidate = candidateGrid();
        var original = contrat.getGrilleTarifaire();
        contrat.getVehicules().add(saved.getVehicule());
        contrat.getGaranties().add(saved);

        Contrat pricing = ReflectionTestUtils.invokeMethod(service, "tariffGridContext", contrat, 17L);

        assertThat(pricing).isNotSameAs(contrat);
        assertThat(pricing.getGrilleTarifaire()).isSameAs(candidate);
        assertThat(contrat.getGrilleTarifaire()).isSameAs(original);
        assertThat(pricing.getVehicules()).containsExactly(saved.getVehicule());
        assertThat(contrat.getGaranties()).containsExactly(saved);
    }

    @Test
    void rejectsAnotherCompanyAndUsesTheAgencyScopedGridLookup() {
        var candidate = candidateGrid();
        var otherCompany = new CompagnieAssurance();
        otherCompany.setId(99L);
        candidate.setCompagnieAssurance(otherCompany);

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "tariffGridContext", contrat, 17L))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("compagnie");
        verify(grids).findAccessibleById(1L, 17L);
    }

    @Test
    void inaccessibleGridCannotBeSelected() {
        when(grids.findAccessibleById(1L, 17L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "tariffGridContext", contrat, 17L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void incompatibleUsageBlocksTheSwitchWithoutChangingTheFleet() {
        var candidate = candidateGrid();
        editableFleet();
        contrat.getVehicules().add(saved.getVehicule());
        Contrat pricing = ReflectionTestUtils.invokeMethod(service, "tariffGridContext", contrat, 17L);

        RecalculTarifsBrouillonResponse preview = preview(pricing);

        assertThat(preview.isApplicable()).isFalse();
        assertThat(preview.getBlocagesGroupes()).hasSize(1);
        assertThat(preview.getBlocagesGroupes().get(0).usageId()).isEqualTo(3L);
        assertThat(preview.getApres()).isNull();
        assertThat(contrat.getGrilleTarifaire()).isNotSameAs(candidate);
        assertThat(saved.getVehicule().getUsage()).isSameAs(usage);
    }

    @Test
    void switchStillRequiresConfirmationWhenThereAreNoPremiumChanges() {
        candidateGrid();
        editableFleet();
        Contrat pricing = ReflectionTestUtils.invokeMethod(service, "tariffGridContext", contrat, 17L);
        RecalculTarifsBrouillonResponse preview = preview(pricing);
        assertThat(preview.isApplicable()).isTrue();
        assertThat(preview.isChangementGrille()).isTrue();
        assertThat(preview.isRecalculNecessaire()).isTrue();
        assertThat(preview.getEmpreinte()).hasSize(64);
        assertThat(preview(pricing).getEmpreinte()).isEqualTo(preview.getEmpreinte());
    }

    @Test
    void stalePreviewCannotApplyTheCandidateGrid() {
        candidateGrid();
        editableFleet();
        var original = contrat.getGrilleTarifaire();
        var request = new RecalculTarifsBrouillonRequest();
        request.setGrilleTarifaireId(17L);
        request.setEmpreinte("outdated");

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "applyDraftTariffRecalculationRecord", contrat, request))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("previsualisation");
        assertThat(contrat.getGrilleTarifaire()).isSameAs(original);
    }

    @Test
    void tariffSnapshotUpdatesKeepTheGuaranteeIdentityAndTarget() {
        saved.setId(42L);
        var target = saved.getVehicule();
        var replacement = ContratGarantie.builder().ligneGrilleTarifaire(line(5L))
                .prime(new BigDecimal("125.00")).build();
        ReflectionTestUtils.invokeMethod(service, "applyTariffSnapshot", saved, replacement);
        assertThat(saved.getId()).isEqualTo(42L);
        assertThat(saved.getContrat()).isSameAs(contrat);
        assertThat(saved.getGarantie()).isSameAs(garantie);
        assertThat(saved.getVehicule()).isSameAs(target);
        assertThat(saved.getPrime()).isEqualByComparingTo("125.00");
    }

    private GrilleTarifaire candidateGrid() {
        var candidate = GrilleTarifaire.builder().libelle("Nouvelle grille").build();
        candidate.setId(17L);
        when(grids.findAccessibleById(1L, 17L)).thenReturn(Optional.of(candidate));
        return candidate;
    }

    private void editableFleet() {
        contrat.setTypeContrat(TypeContrat.FLOTTE);
        contrat.setStatut(StatutContrat.DRAFT);
        contrat.setBrouillon(true);
        contrat.setModeSaisieGaranties(ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE);
    }

    private RecalculTarifsBrouillonResponse preview(Contrat pricing) {
        Object result = ReflectionTestUtils.invokeMethod(service, "buildDraftTariffRecalculation", contrat, pricing);
        return ReflectionTestUtils.invokeMethod(result, "response");
    }

    private LigneGrilleTarifaire line(Long id) {
        var line = LigneGrilleTarifaire.builder().grilleTarifaire(contrat.getGrilleTarifaire())
                .garantie(garantie).usage(usage).modeTarification(ModeTarificationGarantie.TAUX).build();
        line.setId(id);
        return line;
    }

    private CreateContratRequest.GarantieInput input() {
        return ReflectionTestUtils.invokeMethod(service, "tariffRecalculationInput", contrat, saved);
    }
}
