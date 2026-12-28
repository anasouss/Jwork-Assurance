package com.assurance.repository;

import com.assurance.entity.CompagnieAssistance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CompagnieAssistanceRepository extends JpaRepository<CompagnieAssistance, Long> {
    @org.springframework.data.jpa.repository.Query("""
            select c from AgenceCompagnieAssistance link join link.compagnieAssistance c
            where link.agence.id = ?1 and link.actif = true and c.actif = true
            order by c.nom
            """)
    java.util.List<CompagnieAssistance> findForProduction(Long agenceId);

    @org.springframework.data.jpa.repository.Query("""
            select c from AgenceCompagnieAssistance link join link.compagnieAssistance c
            where link.agence.id = ?1 and link.actif = true and c.actif = true and c.id = ?2
            """)
    Optional<CompagnieAssistance> findForProductionById(Long agenceId, Long id);

    Optional<CompagnieAssistance> findByCodeIgnoreCase(String code);
}
