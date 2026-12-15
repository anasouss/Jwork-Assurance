package com.assurance.service;

import com.assurance.activity.BusinessActivityRecorder;
import com.assurance.activity.ActivityCommand;
import com.assurance.dto.request.BulkUpdateTarifUsageRequest;
import com.assurance.dto.response.AjustementTarifUsageResponse;
import com.assurance.dto.response.AjustementTarifUsageResponse.StatutApplication;
import com.assurance.entity.AjustementTarifUsage;
import com.assurance.entity.CompagnieAssurance;
import com.assurance.entity.LigneAjustementTarifUsage;
import com.assurance.entity.TarifUsage;
import com.assurance.entity.TarifUsageCompagnie;
import com.assurance.enums.SensAjustementTarifUsage;
import com.assurance.enums.TypeCalculAjustementTarifUsage;
import com.assurance.enums.TypeOperationTarifUsage;
import com.assurance.repository.AjustementTarifUsageRepository;
import com.assurance.repository.CompagnieAssuranceRepository;
import com.assurance.repository.LigneAjustementTarifUsageRepository;
import com.assurance.repository.TarifUsageRepository;
import com.assurance.repository.UtilisateurRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;

@ExtendWith(MockitoExtension.class)
class TarifUsageAjustementServiceTest {

    @Mock
    private TarifUsageRepository tarifUsageRepository;

    @Mock
    private AjustementTarifUsageRepository ajustementRepository;

    @Mock
    private LigneAjustementTarifUsageRepository ligneRepository;

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private BusinessActivityRecorder activityRecorder;

    @Mock
    private CompagnieAssuranceRepository compagnieRepository;

    @InjectMocks
    private TarifUsageAjustementService service;

    @Test
    void consecutiveAdjustmentsAlwaysUseInitialPremium() {
        TarifUsage tarif = tariff("100.00");
        when(tarifUsageRepository.findAll()).thenReturn(List.of(tarif));
        var sequence = new java.util.concurrent.atomic.AtomicLong(20L);
        when(ajustementRepository.save(any(AjustementTarifUsage.class))).thenAnswer(invocation -> {
            AjustementTarifUsage saved = invocation.getArgument(0);
            saved.setId(sequence.getAndIncrement());
            return saved;
        });
        ArgumentCaptor<List<LigneAjustementTarifUsage>> lines = lineCaptor();

        service.apply(adjustment("10"));
        service.apply(adjustment("20"));

        assertThat(lines.getAllValues().get(0).get(0).getPrimeNetteAppliquee()).isEqualByComparingTo("110.00");
        assertThat(lines.getAllValues().get(1).get(0).getPrimeNetteAppliquee()).isEqualByComparingTo("120.00");
        assertThat(tarif.getPrimeNette()).isEqualByComparingTo("100.00");
        ArgumentCaptor<ActivityCommand> events = ArgumentCaptor.forClass(ActivityCommand.class);
        verify(activityRecorder, times(2)).recordGlobalReference(events.capture());
        assertThat(events.getAllValues()).allSatisfy(event -> {
            assertThat(event.agenceId()).isNull();
            assertThat(event.changes()).anySatisfy(change -> {
                assertThat(change.label()).isEqualTo("Début d'application");
                assertThat(change.afterValue()).isEqualTo("14/09/2026");
            });
            assertThat(event.changes()).noneMatch(change -> change.beforeValue() != null);
        });
    }

    @Test
    void resetCreatesAHistoryLineAtInitialPremium() {
        TarifUsage tarif = tariff("1872.10");
        when(tarifUsageRepository.findAll()).thenReturn(List.of(tarif));
        when(ajustementRepository.save(any(AjustementTarifUsage.class))).thenAnswer(invocation -> {
            AjustementTarifUsage saved = invocation.getArgument(0);
            saved.setId(20L);
            return saved;
        });
        ArgumentCaptor<List<LigneAjustementTarifUsage>> lines = lineCaptor();

        BulkUpdateTarifUsageRequest request = new BulkUpdateTarifUsageRequest();
        request.setTypeOperation(TypeOperationTarifUsage.REINITIALISATION);
        request.setDateDebut(LocalDate.of(2026, 9, 14));
        service.apply(request);

        LigneAjustementTarifUsage line = lines.getValue().get(0);
        assertThat(line.getPrimeNetteInitiale()).isEqualByComparingTo("1872.10");
        assertThat(line.getPrimeNetteAppliquee()).isEqualByComparingTo("1872.10");
        assertThat(tarif.getPrimeNette()).isEqualByComparingTo("1872.10");
    }

    @Test
    void companyBaseAppliesOnlyToThatCompanyDuringItsPeriod() {
        TarifUsage tarif = tariff("100");
        CompagnieAssurance company = company(7L);
        LocalDate start = LocalDate.of(2027, 1, 1);
        LocalDate end = start.plusMonths(1);
        attachRate(tarif, company, start, end, "125");

        assertThat(service.resolvePrimeNettes(List.of(tarif), start, 7L).get(1L)).isEqualByComparingTo("125");
        assertThat(service.resolvePrimeNettes(List.of(tarif), end, 7L).get(1L)).isEqualByComparingTo("125");
        assertThat(service.resolvePrimeNettes(List.of(tarif), end.plusDays(1), 7L).get(1L)).isEqualByComparingTo("100");
        assertThat(service.resolvePrimeNettes(List.of(tarif), start, 8L).get(1L)).isEqualByComparingTo("100");
        tarif.setPrimeNette(null);
        assertThat(service.resolvePrimeNettes(List.of(tarif), start, 8L).get(1L)).isNull();
    }

    @Test
    void historyMarksOnlyTheEffectiveOperationAndFutureEntries() {
        LocalDate today = LocalDate.now();
        TarifUsage tarif = tariff("100");
        var company = company(7L);
        var scheduled = historyReset(31L, company, today.plusDays(2));
        var effective = historyReset(30L, company, today.minusDays(1));
        var replaced = historyReset(29L, null, today.minusDays(2));
        var page = new PageImpl<>(List.of(scheduled, effective, replaced));
        when(ajustementRepository.findHistory(1L, 7L, PageRequest.of(0, 20))).thenReturn(page);
        when(tarifUsageRepository.findById(1L)).thenReturn(Optional.of(tarif));
        when(ligneRepository.findApplicableForCompany(Set.of(1L), today, 7L)).thenReturn(List.of(
                LigneAjustementTarifUsage.builder().tarifUsage(tarif).ajustement(effective).build(),
                LigneAjustementTarifUsage.builder().tarifUsage(tarif).ajustement(replaced).build()
        ));

        assertThat(service.history(0, 20, 1L, 7L).getItems())
                .extracting(AjustementTarifUsageResponse::getStatutApplication)
                .containsExactly(StatutApplication.PROGRAMME, StatutApplication.EN_VIGUEUR, null);
    }

    @Test
    void resolvedPremiumReportsTheRuleAppliedToTheSelectedCompanyAndDate() {
        TarifUsage tarif = tariff("100");
        LocalDate date = LocalDate.of(2027, 1, 15);
        CompagnieAssurance company = company(7L);
        attachRate(tarif, company, date.minusDays(14), date.plusDays(14), "125");
        var companyAdjustment = AjustementTarifUsage.builder()
                .compagnie(company)
                .typeOperation(TypeOperationTarifUsage.AJUSTEMENT)
                .typeCalcul(TypeCalculAjustementTarifUsage.MONTANT_FIXE)
                .sens(SensAjustementTarifUsage.BAISSE)
                .valeur(new BigDecimal("15"))
                .dateDebut(date)
                .dateFin(date)
                .build();
        var commonAdjustment = AjustementTarifUsage.builder()
                .typeOperation(TypeOperationTarifUsage.AJUSTEMENT)
                .typeCalcul(TypeCalculAjustementTarifUsage.POURCENTAGE)
                .sens(SensAjustementTarifUsage.HAUSSE)
                .valeur(new BigDecimal("10"))
                .dateDebut(date.minusDays(1))
                .build();
        var companyLine = LigneAjustementTarifUsage.builder().tarifUsage(tarif).ajustement(companyAdjustment).build();
        var commonLine = LigneAjustementTarifUsage.builder().tarifUsage(tarif).ajustement(commonAdjustment).build();
        when(ligneRepository.findApplicableForCompany(Set.of(1L), date, 7L)).thenReturn(List.of(companyLine, commonLine));
        when(ligneRepository.findApplicableForCompany(Set.of(1L), date.plusDays(1), 7L)).thenReturn(List.of(commonLine));

        var companyPremium = service.resolvePremiums(List.of(tarif), date, 7L).get(1L);
        assertThat(companyPremium.amount()).isEqualByComparingTo("110");
        assertThat(companyPremium.adjustment().typeCalcul()).isEqualTo(TypeCalculAjustementTarifUsage.MONTANT_FIXE);
        assertThat(companyPremium.adjustment().valeur()).isEqualByComparingTo("15");

        var laterPremium = service.resolvePremiums(List.of(tarif), date.plusDays(1), 7L).get(1L);
        assertThat(laterPremium.amount()).isEqualByComparingTo("137.50");
        assertThat(laterPremium.adjustment().typeCalcul()).isEqualTo(TypeCalculAjustementTarifUsage.POURCENTAGE);
    }

    @Test
    void multiCompanyFixedAdjustmentUsesEachCompanyBase() {
        TarifUsage tarif = tariff("100");
        CompagnieAssurance first = company(7L);
        CompagnieAssurance second = company(8L);
        var request = adjustment("15");
        request.setTypeCalcul(TypeCalculAjustementTarifUsage.MONTANT_FIXE);
        request.setCompagnieIds(List.of(7L, 8L));
        attachRate(tarif, first, request.getDateDebut(), null, "125");
        when(tarifUsageRepository.findAll()).thenReturn(List.of(tarif));
        when(compagnieRepository.findAllById(any())).thenReturn(List.of(first, second));
        when(ajustementRepository.save(any(AjustementTarifUsage.class))).thenAnswer(invocation -> {
            AjustementTarifUsage saved = invocation.getArgument(0);
            saved.setId(saved.getCompagnie().getId());
            return saved;
        });
        var lines = lineCaptor();

        assertThat(service.apply(request).getNombreTarifs()).isEqualTo(1);
        assertThat(lines.getAllValues().get(0).get(0).getPrimeNetteAppliquee()).isEqualByComparingTo("140");
        assertThat(lines.getAllValues().get(1).get(0).getPrimeNetteAppliquee()).isEqualByComparingTo("115");
    }

    private AjustementTarifUsage historyReset(Long id, CompagnieAssurance company, LocalDate start) {
        var batch = AjustementTarifUsage.builder().compagnie(company)
                .typeOperation(TypeOperationTarifUsage.REINITIALISATION).dateDebut(start).build();
        batch.setId(id);
        return batch;
    }

    private CompagnieAssurance company(Long id) {
        CompagnieAssurance company = new CompagnieAssurance();
        company.setId(id);
        company.setNom("Compagnie " + id);
        return company;
    }

    private void attachRate(TarifUsage tarif, CompagnieAssurance company, LocalDate start, LocalDate end, String amount) {
        TarifUsageCompagnie rate = new TarifUsageCompagnie();
        rate.setTarifUsage(tarif);
        rate.setCompagnie(company);
        rate.setDateDebut(start);
        rate.setDateFin(end);
        rate.setPrimeNette(new BigDecimal(amount));
        tarif.getTarifsCompagnies().add(rate);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private ArgumentCaptor<List<LigneAjustementTarifUsage>> lineCaptor() {
        ArgumentCaptor<List<LigneAjustementTarifUsage>> captor = ArgumentCaptor.forClass((Class) List.class);
        when(ligneRepository.saveAll(captor.capture())).thenAnswer(invocation -> invocation.getArgument(0));
        return captor;
    }

    private TarifUsage tariff(String premium) {
        TarifUsage tarif = new TarifUsage();
        tarif.setId(1L);
        tarif.setActif(true);
        tarif.setPrimeNette(new BigDecimal(premium));
        return tarif;
    }

    private BulkUpdateTarifUsageRequest adjustment(String value) {
        BulkUpdateTarifUsageRequest request = new BulkUpdateTarifUsageRequest();
        request.setTypeOperation(TypeOperationTarifUsage.AJUSTEMENT);
        request.setTypeCalcul(TypeCalculAjustementTarifUsage.POURCENTAGE);
        request.setSens(SensAjustementTarifUsage.HAUSSE);
        request.setValue(new BigDecimal(value));
        request.setDateDebut(LocalDate.of(2026, 9, 14));
        return request;
    }
}
