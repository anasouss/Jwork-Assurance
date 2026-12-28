package com.assurance.repository;

import com.assurance.entity.CompagnieAssurance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CompagnieAssuranceRepository extends JpaRepository<CompagnieAssurance, Long> {
    @org.springframework.data.jpa.repository.Query("""
            select c from AgenceCompagnieAssurance link join link.compagnieAssurance c
            where link.agence.id = ?1 and link.actif = true and c.actif = true
            order by c.ordreAffichage, c.nom
            """)
    java.util.List<CompagnieAssurance> findForProduction(Long agenceId);

    @org.springframework.data.jpa.repository.Query("""
            select c from AgenceCompagnieAssurance link join link.compagnieAssurance c
            where link.agence.id = ?1 and link.actif = true and c.actif = true and c.id = ?2
            """)
    Optional<CompagnieAssurance> findForProductionById(Long agenceId, Long id);

    Optional<CompagnieAssurance> findByCode(String code);

    Optional<CompagnieAssurance> findByCodeIgnoreCase(String code);

    Optional<CompagnieAssurance> findByPrefixeDossierIgnoreCase(String prefixeDossier);
}
