package com.assurance.repository;

import com.assurance.entity.TarifUsage;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface TarifUsageRepository extends JpaRepository<TarifUsage, Long> {

    @Override
    @EntityGraph(attributePaths = {"usage", "categorieTransport", "carburants", "sousClasse", "tarifsCompagnies.compagnie"})
    List<TarifUsage> findAll();

    @Override
    @EntityGraph(attributePaths = {"usage", "categorieTransport", "carburants", "sousClasse"})
    Optional<TarifUsage> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select tarif from TarifUsage tarif where tarif.id = :id")
    Optional<TarifUsage> findForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"usage", "categorieTransport", "carburants", "sousClasse", "tarifsCompagnies.compagnie"})
    List<TarifUsage> findByUsage_IdAndActifTrue(Long usageId);
}
