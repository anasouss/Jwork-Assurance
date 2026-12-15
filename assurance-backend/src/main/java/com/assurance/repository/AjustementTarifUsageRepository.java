package com.assurance.repository;

import com.assurance.entity.AjustementTarifUsage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AjustementTarifUsageRepository extends JpaRepository<AjustementTarifUsage, Long> {
    Page<AjustementTarifUsage> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    @Query("""
            select ajustement from AjustementTarifUsage ajustement
            left join ajustement.compagnie compagnie
            where (:compagnieId is null or compagnie.id is null or compagnie.id = :compagnieId)
              and (:tarifId is null or exists (
                  select ligne.id from LigneAjustementTarifUsage ligne
                  where ligne.ajustement = ajustement and ligne.tarifUsage.id = :tarifId
              ))
            order by ajustement.createdAt desc, ajustement.id desc
            """)
    Page<AjustementTarifUsage> findHistory(
            @Param("tarifId") Long tarifId,
            @Param("compagnieId") Long compagnieId,
            Pageable pageable);
}
