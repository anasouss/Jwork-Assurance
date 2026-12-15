package com.assurance.repository;

import com.assurance.entity.LigneAjustementTarifUsage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface LigneAjustementTarifUsageRepository extends JpaRepository<LigneAjustementTarifUsage, Long> {

    boolean existsByTarifUsageId(Long tarifUsageId);

    @EntityGraph(attributePaths = {
            "tarifUsage",
            "tarifUsage.usage",
            "tarifUsage.categorieTransport",
            "tarifUsage.carburants",
            "tarifUsage.sousClasse"
    })
    List<LigneAjustementTarifUsage> findByAjustementIdOrderByTarifUsageIdAsc(Long ajustementId);

    @EntityGraph(attributePaths = {
            "tarifUsage",
            "tarifUsage.usage",
            "tarifUsage.categorieTransport",
            "tarifUsage.carburants",
            "tarifUsage.sousClasse"
    })
    List<LigneAjustementTarifUsage> findByAjustementIdAndTarifUsageId(Long ajustementId, Long tarifUsageId);

    @Query("""
            select ligne
            from LigneAjustementTarifUsage ligne
            join fetch ligne.ajustement ajustement
            where ligne.tarifUsage.id = :tarifId
              and ajustement.compagnie is null
              and ajustement.dateDebut <= :dateReference
              and (ajustement.dateFin is null or ajustement.dateFin >= :dateReference)
            order by ajustement.createdAt desc, ajustement.id desc
            """)
    List<LigneAjustementTarifUsage> findApplicable(
            @Param("tarifId") Long tarifId,
            @Param("dateReference") LocalDate dateReference,
            Pageable pageable
    );

    @Query("""
            select ligne
            from LigneAjustementTarifUsage ligne
            join fetch ligne.ajustement ajustement
            where ligne.tarifUsage.id in :tarifIds
              and ajustement.compagnie is null
              and ajustement.dateDebut <= :dateReference
              and (ajustement.dateFin is null or ajustement.dateFin >= :dateReference)
            order by ajustement.createdAt desc, ajustement.id desc
            """)
    List<LigneAjustementTarifUsage> findApplicable(
            @Param("tarifIds") Collection<Long> tarifIds,
            @Param("dateReference") LocalDate dateReference
    );

    @Query("""
            select ligne
            from LigneAjustementTarifUsage ligne
            join fetch ligne.ajustement ajustement
            left join ajustement.compagnie company
            where ligne.tarifUsage.id in :tarifIds
              and (company.id is null or company.id = :compagnieId)
              and ajustement.dateDebut <= :dateReference
              and (ajustement.dateFin is null or ajustement.dateFin >= :dateReference)
            order by case when company.id is null then 1 else 0 end,
                     ajustement.createdAt desc, ajustement.id desc
            """)
    List<LigneAjustementTarifUsage> findApplicableForCompany(
            @Param("tarifIds") Collection<Long> tarifIds,
            @Param("dateReference") LocalDate dateReference,
            @Param("compagnieId") Long compagnieId
    );
}
