package com.assurance.repository;

import com.assurance.entity.AjustementTarifUsage;
import com.assurance.entity.CompagnieAssurance;
import com.assurance.entity.LigneAjustementTarifUsage;
import com.assurance.entity.TarifUsage;
import com.assurance.entity.Usage;
import com.assurance.enums.TypeOperationTarifUsage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(showSql = false, properties = {
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class TarifUsageAdjustmentScopeTest {
    @Autowired
    private LigneAjustementTarifUsageRepository repository;

    @Autowired
    private AjustementTarifUsageRepository historyRepository;

    @Autowired
    private TestEntityManager em;

    @Test
    void companyAdjustmentWinsUntilItExpiresAndNeverAppliesToAnotherCompany() {
        var first = em.persist(CompagnieAssurance.builder().code("RATE-A").nom("Compagnie A").build());
        var second = em.persist(CompagnieAssurance.builder().code("RATE-B").nom("Compagnie B").build());
        var usage = em.persist(Usage.builder().code("RATE-U").libelle("Usage").build());
        var tarif = em.persist(TarifUsage.builder().usage(usage).primeNette(BigDecimal.TEN).build());
        var start = LocalDate.of(2027, 1, 1);
        var end = start.plusDays(10);
        var firstBatch = adjustment(tarif, first, start, end);
        var secondBatch = adjustment(tarif, second, start, null);
        var sharedBatch = adjustment(tarif, null, start, null);
        em.flush();
        em.clear();

        var ids = List.of(tarif.getId());
        assertThat(repository.findApplicableForCompany(ids, end, first.getId()))
                .extracting(line -> line.getAjustement().getId()).containsExactly(firstBatch, sharedBatch);
        assertThat(repository.findApplicableForCompany(ids, end, second.getId()))
                .extracting(line -> line.getAjustement().getId()).containsExactly(secondBatch, sharedBatch);
        assertThat(repository.findApplicableForCompany(ids, end.plusDays(1), first.getId()))
                .extracting(line -> line.getAjustement().getId()).containsExactly(sharedBatch);
        assertThat(repository.findApplicable(ids, end))
                .extracting(line -> line.getAjustement().getId()).containsExactly(sharedBatch);
    }

    @Test
    void historyFiltersBeforePaginationAndIncludesScheduledAndCommonOperations() {
        var first = em.persist(CompagnieAssurance.builder().code("HIST-A").nom("Compagnie A").build());
        var second = em.persist(CompagnieAssurance.builder().code("HIST-B").nom("Compagnie B").build());
        var usage = em.persist(Usage.builder().code("HIST-U").libelle("Usage").build());
        var tarif = em.persist(TarifUsage.builder().usage(usage).primeNette(BigDecimal.TEN).build());
        var otherTarif = em.persist(TarifUsage.builder().usage(usage).primeNette(BigDecimal.ONE).build());
        var common = adjustment(tarif, null, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31));
        var scheduled = adjustment(tarif, first, LocalDate.of(2030, 1, 1), null);
        adjustment(tarif, second, LocalDate.of(2030, 1, 1), null);
        adjustment(otherTarif, first, LocalDate.of(2030, 1, 1), null);
        em.persist(LigneAjustementTarifUsage.builder()
                .ajustement(em.find(AjustementTarifUsage.class, scheduled)).tarifUsage(otherTarif).build());
        em.flush();
        em.clear();

        var firstPage = historyRepository.findHistory(tarif.getId(), first.getId(), PageRequest.of(0, 1));
        assertThat(firstPage.getTotalElements()).isEqualTo(2);
        assertThat(firstPage.getContent()).extracting(AjustementTarifUsage::getId).containsExactly(scheduled);
        assertThat(historyRepository.findHistory(tarif.getId(), first.getId(), PageRequest.of(1, 1)).getContent())
                .extracting(AjustementTarifUsage::getId).containsExactly(common);
        assertThat(repository.findByAjustementIdAndTarifUsageId(scheduled, tarif.getId()))
                .extracting(line -> line.getTarifUsage().getId()).containsExactly(tarif.getId());
    }

    private Long adjustment(TarifUsage tarif, CompagnieAssurance company, LocalDate start, LocalDate end) {
        var batch = em.persist(AjustementTarifUsage.builder().compagnie(company)
                .typeOperation(TypeOperationTarifUsage.REINITIALISATION)
                .dateDebut(start).dateFin(end).motif("test").build());
        em.persist(LigneAjustementTarifUsage.builder().ajustement(batch).tarifUsage(tarif).build());
        return batch.getId();
    }
}
