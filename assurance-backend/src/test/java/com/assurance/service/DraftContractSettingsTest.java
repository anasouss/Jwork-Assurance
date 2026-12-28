package com.assurance.service;

import com.assurance.activity.BusinessActivityRecorder;
import com.assurance.dto.request.CreateContratRequest;
import com.assurance.dto.response.DraftContractSettingsPreview;
import com.assurance.entity.Agence;
import com.assurance.entity.BrancheAssurance;
import com.assurance.entity.CompagnieAssurance;
import com.assurance.entity.Contrat;
import com.assurance.entity.GrilleTarifaire;
import com.assurance.entity.Usage;
import com.assurance.entity.Vehicule;
import com.assurance.enums.ModeSaisieGarantieContrat;
import com.assurance.enums.StatutContrat;
import com.assurance.enums.TypeContrat;
import com.assurance.exception.BadRequestException;
import com.assurance.repository.AssistanceContratRepository;
import com.assurance.repository.CompagnieAssuranceRepository;
import com.assurance.repository.ContratGarantieRepository;
import com.assurance.repository.ContratRepository;
import com.assurance.repository.GrilleTarifaireRepository;
import com.assurance.repository.RemorqueRepository;
import com.assurance.repository.VehiculeRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DraftContractSettingsTest {
    @Mock private ContratRepository contracts;
    @Mock private GrilleTarifaireRepository grids;
    @Mock private CompagnieAssuranceRepository companies;
    @Mock private VehiculeRepository vehicles;
    @Mock private RemorqueRepository trailers;
    @Mock private ContratGarantieRepository guarantees;
    @Mock private AssistanceContratRepository assistances;
    @Mock private EcheanceService echeanceService;
    @Mock private BusinessActivityRecorder activityRecorder;
    @InjectMocks private ContratService service;

    private Contrat draft;
    private Vehicule vehicle;
    private CreateContratRequest request;
    private final LocalDate originalStart = LocalDate.of(2026, 1, 1);

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("operator", null, "PERM_contrat:create"));
        ReflectionTestUtils.setField(service, "objectMapper", new ObjectMapper().findAndRegisterModules());
        var agence = new Agence();
        agence.setId(1L);
        var company = new CompagnieAssurance();
        company.setId(2L);
        var branch = new BrancheAssurance();
        branch.setId(3L);
        draft = Contrat.builder().agence(agence).brancheAssurance(branch).compagnieAssurance(company)
                .typeContrat(TypeContrat.PARTICULIER).statut(StatutContrat.DRAFT).brouillon(true)
                .dateEffet(originalStart).dateEcheance(originalStart.plusYears(1).minusDays(1)).build();
        draft.setId(10L);
        vehicle = Vehicule.builder().contrat(draft).immatriculation("12345-A-33")
                .dateEffet(originalStart).crm("0.90").build();
        vehicle.setId(20L);
        request = new CreateContratRequest();
        request.setTypeContrat(TypeContrat.PARTICULIER);
        request.setCompagnieAssuranceId(2L);
        request.setDateEffet(originalStart.plusYears(1));
        request.setDateEcheance(originalStart.plusYears(2).minusDays(1));
        when(companies.findForProductionById(1L, 2L)).thenReturn(Optional.of(company));
        when(vehicles.findActiveByContratIdOrderByCreatedAtAsc(10L)).thenReturn(List.of(vehicle));
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void previewOfNewPeriodDoesNotMutateSavedTargets() {
        when(contracts.findByAgenceIdAndId(1L, 10L)).thenReturn(Optional.of(draft));
        vehicle.setUsage(Usage.builder().code("C1").build());

        var preview = service.previewDraftSettings(1L, 10L, request);

        assertThat(preview.confirmationRequise()).isTrue();
        assertThat(preview.modifications()).anySatisfy(change -> {
            assertThat(change.avant()).isEqualTo("01/01/2026");
            assertThat(change.apres()).isEqualTo("01/01/2027");
        });
        assertThat(preview.vehicules()).containsExactly("12345-A-33");
        assertThat(preview.cibles()).containsExactly(new DraftContractSettingsPreview.Cible(0, false, "12345-A-33", "C1"));
        assertThat(draft.getDateEffet()).isEqualTo(originalStart);
        assertThat(vehicle.getDateEffet()).isEqualTo(originalStart);
    }

    @Test
    void refusesConfirmationOfAnOutdatedPreview() {
        when(contracts.findByAgenceIdAndId(1L, 10L)).thenReturn(Optional.of(draft));
        when(contracts.findByAgenceIdAndIdForUpdate(1L, 10L)).thenReturn(Optional.of(draft));
        var preview = service.previewDraftSettings(1L, 10L, request);
        vehicle.setUpdatedAt(originalStart.atStartOfDay());

        assertThatThrownBy(() -> service.applyDraftSettings(1L, 10L, request, preview.empreinte()))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("prévisualisation");
        assertThat(vehicle.getDateEffet()).isEqualTo(originalStart);
        verifyNoInteractions(activityRecorder);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0,9", "0.9", " 0,900 "})
    void acceptsBothSeparatorsAndDisplaysTheSameFleetCrm(String input) {
        var grid = GrilleTarifaire.builder().compagnieAssurance(draft.getCompagnieAssurance()).actif(true).build();
        grid.setId(8L);
        draft.setTypeContrat(TypeContrat.FLOTTE);
        draft.setGrilleTarifaire(grid);
        draft.setModeSaisieGaranties(ModeSaisieGarantieContrat.AUTOMATIQUE_GRILLE);
        draft.setCrmPartage(true);
        draft.setCrmPartageValeur("1.0");
        request.setTypeContrat(TypeContrat.FLOTTE);
        request.setGrilleTarifaireId(8L);
        request.setCrmPartage(true);
        request.setCrmPartageValeur(input);
        when(contracts.findByAgenceIdAndId(1L, 10L)).thenReturn(Optional.of(draft));
        when(grids.findAccessibleById(1L, 8L)).thenReturn(Optional.of(grid));

        assertThat(service.previewDraftSettings(1L, 10L, request).modifications())
                .filteredOn(change -> "CRM flotte".equals(change.champ()))
                .singleElement().satisfies(change -> {
                    assertThat(change.avant()).isEqualTo("1");
                    assertThat(change.apres()).isEqualTo("0,9");
                });
    }
}
