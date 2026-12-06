package com.assurance.repository;

import com.assurance.entity.Contrat;
import com.assurance.enums.TypeContrat;
import com.assurance.enums.StatutContrat;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.time.LocalDate;
import java.time.LocalDateTime;

public interface ContratRepository extends JpaRepository<Contrat, Long> {

    @EntityGraph(attributePaths = {
            "agence", "compagnieAssurance", "convention", "payeurPrime",
            "payeurPrime.ville", "groupeFacturation", "groupeFacturation.clientTresorerie"
    })
    @Query("""
            select c from Contrat c
            where c.agence.id = :agenceId
              and c.typeContrat = com.assurance.enums.TypeContrat.CONVENTION
              and c.statut <> com.assurance.enums.StatutContrat.DRAFT
              and c.prospection = false
              and c.brouillon = false
              and (lower(trim(coalesce(c.modeReglement, ''))) = 'facture'
                   or exists (select m.id from MouvementContrat m where m.contrat = c
                       and m.statut = com.assurance.enums.StatutMouvementContrat.VALIDE
                       and m.modeReglementConvention = com.assurance.enums.ModeReglementConvention.FACTURE))
              and c.dateEffet is not null
              and c.dateEcheance is not null
            order by c.dateEffet, c.id
            """)
    List<Contrat> findConventionInvoiceContracts(@Param("agenceId") Long agenceId);
    long countByAgenceIdAndProspectionFalseAndBrouillonFalseAndStatut(Long agenceId, StatutContrat statut);

    long countByAgenceIdAndProspectionFalseAndBrouillonTrue(Long agenceId);

    @Query("""
            select count(c)
            from Contrat c
            where c.agence.id = :agenceId
              and c.prospection = false
              and c.brouillon = false
              and c.statut = com.assurance.enums.StatutContrat.ACTIVE
              and c.dateEffet <= :dateReference
              and c.dateEcheance >= :dateReference
            """)
    long countActivePortfolioAt(
            @Param("agenceId") Long agenceId,
            @Param("dateReference") LocalDate dateReference
    );

    long countByAgenceIdAndProspectionFalseAndBrouillonFalseAndStatutAndDateEcheanceBetween(
            Long agenceId,
            StatutContrat statut,
            LocalDate dateDu,
            LocalDate dateAu
    );

    @Query("""
            select c.typeContrat, count(c)
            from Contrat c
            where c.agence.id = :agenceId
              and c.prospection = false
              and c.brouillon = false
              and c.statut = com.assurance.enums.StatutContrat.ACTIVE
            group by c.typeContrat
            order by c.typeContrat
            """)
    List<Object[]> countActivePortfolioByType(@Param("agenceId") Long agenceId);

    @Query("""
            select c.typeContrat, count(c)
            from Contrat c
            where c.agence.id = :agenceId
              and c.prospection = false
              and c.brouillon = false
              and c.statut = com.assurance.enums.StatutContrat.ACTIVE
              and c.dateEffet <= :dateReference
              and c.dateEcheance >= :dateReference
            group by c.typeContrat
            order by c.typeContrat
            """)
    List<Object[]> countActivePortfolioByTypeAt(
            @Param("agenceId") Long agenceId,
            @Param("dateReference") LocalDate dateReference
    );

    @Query("""
            select c.brancheAssurance.code, c.brancheAssurance.libelle, count(c)
            from Contrat c
            where c.agence.id = :agenceId
              and c.prospection = false
              and c.brouillon = false
              and c.statut = com.assurance.enums.StatutContrat.ACTIVE
              and c.dateEffet <= :dateReference
              and c.dateEcheance >= :dateReference
            group by c.brancheAssurance.code, c.brancheAssurance.libelle
            order by c.brancheAssurance.libelle
            """)
    List<Object[]> countActivePortfolioByBranchAt(
            @Param("agenceId") Long agenceId,
            @Param("dateReference") LocalDate dateReference
    );

    @Query("""
            select c.agence.id,
                   sum(case when c.prospection = false
                                  and c.brouillon = false
                                  and c.statut = com.assurance.enums.StatutContrat.ACTIVE
                            then 1 else 0 end),
                   sum(case when c.prospection = false and c.brouillon = true
                            then 1 else 0 end),
                   sum(case when c.prospection = true then 1 else 0 end),
                   sum(case when c.prospection = false
                                  and c.brouillon = false
                                  and c.statut = com.assurance.enums.StatutContrat.ACTIVE
                                  and c.dateEcheance between :dateDu and :dateAu
                            then 1 else 0 end)
            from Contrat c
            where (:agenceId is null or c.agence.id = :agenceId)
            group by c.agence.id
            """)
    List<Object[]> countPlatformPortfolioByAgency(
            @Param("agenceId") Long agenceId,
            @Param("dateDu") LocalDate dateDu,
            @Param("dateAu") LocalDate dateAu
    );

    List<Contrat> findByAgenceIdOrderByCreatedAtDesc(Long agenceId);

    @EntityGraph(attributePaths = {"compagnieAssurance", "convention", "contratOrigine"})
    List<Contrat> findByAgenceIdAndIdIn(Long agenceId, List<Long> ids);

    List<Contrat> findByAgenceIdAndContratOrigineIdIn(Long agenceId, List<Long> contratOrigineIds);

    @Query(value = """
            select c.id
            from Contrat c
            left join c.compagnieAssurance compagnie
            where c.agence.id = :agenceId
              and c.prospection = false
              and not exists (
                    select 1
                    from Contrat renewal
                    where renewal.contratOrigine = c
                      and renewal.agence.id = :agenceId
                      and renewal.prospection = false
              )
              and (:brancheId is null
                   or (:includeLinkedAssistance = false and c.brancheAssurance.id = :brancheId)
                   or (:includeLinkedAssistance = true and exists (
                        select linkedAssistance.id from AssistanceContrat linkedAssistance
                        where linkedAssistance.contrat = c
                          and linkedAssistance.actif = true
                          and linkedAssistance.brancheAssurance.id = :brancheId
                          and (:compagnieAssistanceId is null
                               or linkedAssistance.compagnieAssistance.id = :compagnieAssistanceId)
                          and (:typeAssistance is null
                               or lower(coalesce(linkedAssistance.produitAssistance.type, '')) = :typeAssistance)
                          and (:produitAssistanceId is null
                               or linkedAssistance.produitAssistance.id = :produitAssistanceId)
                          and (:numeroPolice is null
                               or lower(coalesce(linkedAssistance.numeroContratOuQuittance, '')) like concat('%', :numeroPolice, '%'))
                          and (:dateDu is null
                               or (:typeDate = 'EFFET' and linkedAssistance.dateEffet >= :dateDu)
                               or (:typeDate = 'ECHEANCE' and linkedAssistance.dateEcheance >= :dateDu))
                          and (:dateAu is null
                               or (:typeDate = 'EFFET' and linkedAssistance.dateEffet <= :dateAu)
                               or (:typeDate = 'ECHEANCE' and linkedAssistance.dateEcheance <= :dateAu))
                   )))
              and (:typeContrat is null or (
                    c.typeContrat = :typeContrat
                    and upper(coalesce(c.brancheAssurance.code, '')) <> 'ASSISTANCE'
              ))
              and (:compagnieId is null or compagnie.id = :compagnieId)
              and (:compagnieAssistanceId is null or exists (
                    select assistance.id from AssistanceContrat assistance
                    where assistance.contrat = c
                      and assistance.actif = true
                      and assistance.compagnieAssistance.id = :compagnieAssistanceId
              ))
              and (:typeAssistance is null or exists (
                    select assistance.id from AssistanceContrat assistance
                    where assistance.contrat = c
                      and assistance.actif = true
                      and lower(coalesce(assistance.produitAssistance.type, '')) = :typeAssistance
              ))
              and (:produitAssistanceId is null or exists (
                    select assistance.id from AssistanceContrat assistance
                    where assistance.contrat = c
                      and assistance.actif = true
                      and assistance.produitAssistance.id = :produitAssistanceId
              ))
              and (:contratId is null or c.id = :contratId)
              and (:numeroPolice is null
                   or :includeLinkedAssistance = true
                   or lower(coalesce(c.numeroPolice, '')) like concat('%', :numeroPolice, '%'))
              and (:clientId is null or exists (
                    select 1 from ContratClient cc
                    where cc.contrat = c and cc.client.id = :clientId
              ))
              and (:search is null or
                    lower(coalesce(c.numeroContrat, '')) like concat('%', :search, '%') or
                    lower(coalesce(c.numeroDossier, '')) like concat('%', :search, '%') or
                    lower(coalesce(c.numeroPolice, '')) like concat('%', :search, '%') or
                    lower(coalesce(compagnie.code, '')) like concat('%', :search, '%') or
                    lower(coalesce(compagnie.nom, '')) like concat('%', :search, '%') or
                    exists (
                        select 1 from ContratClient cc
                        where cc.contrat = c and (
                            lower(coalesce(cc.client.codeClient, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.cin, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.passport, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.rc, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.ice, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.nom, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.prenom, '')) like concat('%', :search, '%') or
                            lower(concat(coalesce(cc.client.nom, ''), ' ', coalesce(cc.client.prenom, ''))) like concat('%', :search, '%') or
                            lower(concat(coalesce(cc.client.prenom, ''), ' ', coalesce(cc.client.nom, ''))) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.raisonSociale, '')) like concat('%', :search, '%')
                        )
                    ) or
                    exists (
                        select 1 from Vehicule v
                        where v.contrat = c and (
                            lower(coalesce(v.immatriculation, '')) like concat('%', :search, '%') or
                            lower(coalesce(v.immatriculationProvisoire, '')) like concat('%', :search, '%')
                        )
                    ) or
                    exists (
                        select assistance.id from AssistanceContrat assistance
                        where assistance.contrat = c
                          and assistance.actif = true
                          and (
                              lower(coalesce(assistance.numeroContratOuQuittance, '')) like concat('%', :search, '%') or
                              lower(coalesce(assistance.compagnieAssistance.code, '')) like concat('%', :search, '%') or
                              lower(coalesce(assistance.compagnieAssistance.nom, '')) like concat('%', :search, '%') or
                              lower(coalesce(assistance.produit, '')) like concat('%', :search, '%')
                          )
                    )
              )
              and (:dateDu is null
                   or (:includeLinkedAssistance = false and (
                        (:typeDate = 'EFFET' and c.dateEffet >= :dateDu)
                        or (:typeDate = 'ECHEANCE' and c.dateEcheance >= :dateDu)
                   ))
                   or :includeLinkedAssistance = true)
              and (:dateAu is null
                   or (:includeLinkedAssistance = false and (
                        (:typeDate = 'EFFET' and c.dateEffet <= :dateAu)
                        or (:typeDate = 'ECHEANCE' and c.dateEcheance <= :dateAu)
                   ))
                   or :includeLinkedAssistance = true)
            order by c.createdAt desc, c.id desc
            """,
            countQuery = """
            select count(c.id)
            from Contrat c
            left join c.compagnieAssurance compagnie
            where c.agence.id = :agenceId
              and c.prospection = false
              and not exists (
                    select 1
                    from Contrat renewal
                    where renewal.contratOrigine = c
                      and renewal.agence.id = :agenceId
                      and renewal.prospection = false
              )
              and (:brancheId is null
                   or (:includeLinkedAssistance = false and c.brancheAssurance.id = :brancheId)
                   or (:includeLinkedAssistance = true and exists (
                        select linkedAssistance.id from AssistanceContrat linkedAssistance
                        where linkedAssistance.contrat = c
                          and linkedAssistance.actif = true
                          and linkedAssistance.brancheAssurance.id = :brancheId
                          and (:compagnieAssistanceId is null
                               or linkedAssistance.compagnieAssistance.id = :compagnieAssistanceId)
                          and (:typeAssistance is null
                               or lower(coalesce(linkedAssistance.produitAssistance.type, '')) = :typeAssistance)
                          and (:produitAssistanceId is null
                               or linkedAssistance.produitAssistance.id = :produitAssistanceId)
                          and (:numeroPolice is null
                               or lower(coalesce(linkedAssistance.numeroContratOuQuittance, '')) like concat('%', :numeroPolice, '%'))
                          and (:dateDu is null
                               or (:typeDate = 'EFFET' and linkedAssistance.dateEffet >= :dateDu)
                               or (:typeDate = 'ECHEANCE' and linkedAssistance.dateEcheance >= :dateDu))
                          and (:dateAu is null
                               or (:typeDate = 'EFFET' and linkedAssistance.dateEffet <= :dateAu)
                               or (:typeDate = 'ECHEANCE' and linkedAssistance.dateEcheance <= :dateAu))
                   )))
              and (:typeContrat is null or (
                    c.typeContrat = :typeContrat
                    and upper(coalesce(c.brancheAssurance.code, '')) <> 'ASSISTANCE'
              ))
              and (:compagnieId is null or compagnie.id = :compagnieId)
              and (:compagnieAssistanceId is null or exists (
                    select assistance.id from AssistanceContrat assistance
                    where assistance.contrat = c
                      and assistance.actif = true
                      and assistance.compagnieAssistance.id = :compagnieAssistanceId
              ))
              and (:typeAssistance is null or exists (
                    select assistance.id from AssistanceContrat assistance
                    where assistance.contrat = c
                      and assistance.actif = true
                      and lower(coalesce(assistance.produitAssistance.type, '')) = :typeAssistance
              ))
              and (:produitAssistanceId is null or exists (
                    select assistance.id from AssistanceContrat assistance
                    where assistance.contrat = c
                      and assistance.actif = true
                      and assistance.produitAssistance.id = :produitAssistanceId
              ))
              and (:contratId is null or c.id = :contratId)
              and (:numeroPolice is null
                   or :includeLinkedAssistance = true
                   or lower(coalesce(c.numeroPolice, '')) like concat('%', :numeroPolice, '%'))
              and (:clientId is null or exists (
                    select 1 from ContratClient cc
                    where cc.contrat = c and cc.client.id = :clientId
              ))
              and (:search is null or
                    lower(coalesce(c.numeroContrat, '')) like concat('%', :search, '%') or
                    lower(coalesce(c.numeroDossier, '')) like concat('%', :search, '%') or
                    lower(coalesce(c.numeroPolice, '')) like concat('%', :search, '%') or
                    lower(coalesce(compagnie.code, '')) like concat('%', :search, '%') or
                    lower(coalesce(compagnie.nom, '')) like concat('%', :search, '%') or
                    exists (
                        select 1 from ContratClient cc
                        where cc.contrat = c and (
                            lower(coalesce(cc.client.codeClient, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.cin, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.passport, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.rc, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.ice, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.nom, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.prenom, '')) like concat('%', :search, '%') or
                            lower(concat(coalesce(cc.client.nom, ''), ' ', coalesce(cc.client.prenom, ''))) like concat('%', :search, '%') or
                            lower(concat(coalesce(cc.client.prenom, ''), ' ', coalesce(cc.client.nom, ''))) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.raisonSociale, '')) like concat('%', :search, '%')
                        )
                    ) or
                    exists (
                        select 1 from Vehicule v
                        where v.contrat = c and (
                            lower(coalesce(v.immatriculation, '')) like concat('%', :search, '%') or
                            lower(coalesce(v.immatriculationProvisoire, '')) like concat('%', :search, '%')
                        )
                    ) or
                    exists (
                        select assistance.id from AssistanceContrat assistance
                        where assistance.contrat = c
                          and assistance.actif = true
                          and (
                              lower(coalesce(assistance.numeroContratOuQuittance, '')) like concat('%', :search, '%') or
                              lower(coalesce(assistance.compagnieAssistance.code, '')) like concat('%', :search, '%') or
                              lower(coalesce(assistance.compagnieAssistance.nom, '')) like concat('%', :search, '%') or
                              lower(coalesce(assistance.produit, '')) like concat('%', :search, '%')
                          )
                    )
              )
              and (:dateDu is null
                   or (:includeLinkedAssistance = false and (
                        (:typeDate = 'EFFET' and c.dateEffet >= :dateDu)
                        or (:typeDate = 'ECHEANCE' and c.dateEcheance >= :dateDu)
                   ))
                   or :includeLinkedAssistance = true)
              and (:dateAu is null
                   or (:includeLinkedAssistance = false and (
                        (:typeDate = 'EFFET' and c.dateEffet <= :dateAu)
                        or (:typeDate = 'ECHEANCE' and c.dateEcheance <= :dateAu)
                   ))
                   or :includeLinkedAssistance = true)
            """)
    Page<Long> searchCurrentContractIds(
            @Param("agenceId") Long agenceId,
            @Param("brancheId") Long brancheId,
            @Param("includeLinkedAssistance") boolean includeLinkedAssistance,
            @Param("typeContrat") TypeContrat typeContrat,
            @Param("typeDate") String typeDate,
            @Param("dateDu") LocalDate dateDu,
            @Param("dateAu") LocalDate dateAu,
            @Param("search") String search,
            @Param("compagnieId") Long compagnieId,
            @Param("compagnieAssistanceId") Long compagnieAssistanceId,
            @Param("typeAssistance") String typeAssistance,
            @Param("produitAssistanceId") Long produitAssistanceId,
            @Param("numeroPolice") String numeroPolice,
            @Param("clientId") Long clientId,
            @Param("contratId") Long contratId,
            Pageable pageable
    );

    @Query(value = """
            select c.id
            from Contrat c
            left join c.compagnieAssurance compagnie
            where c.agence.id = :agenceId
              and c.prospection = true
              and c.typeContrat = com.assurance.enums.TypeContrat.FLOTTE
              and (:compagnieId is null or compagnie.id = :compagnieId)
              and (:dateDu is null or c.createdAt >= :dateDu)
              and (:dateAuExclusive is null or c.createdAt < :dateAuExclusive)
              and (:numeroDevis is null or
                    lower(coalesce(c.numeroDevis, '')) like concat('%', :numeroDevis, '%') or
                    lower(coalesce(c.numeroPolice, '')) like concat('%', :numeroDevis, '%'))
              and (:search is null or
                    lower(coalesce(c.numeroDossier, '')) like concat('%', :search, '%') or
                    lower(coalesce(compagnie.code, '')) like concat('%', :search, '%') or
                    lower(coalesce(compagnie.nom, '')) like concat('%', :search, '%') or
                    exists (
                        select 1 from ContratClient cc
                        where cc.contrat = c and (
                            lower(coalesce(cc.client.codeClient, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.cin, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.rc, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.raisonSociale, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.nom, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.prenom, '')) like concat('%', :search, '%')
                        )
                    )
              )
            order by c.createdAt desc, c.id desc
            """,
            countQuery = """
            select count(c.id)
            from Contrat c
            left join c.compagnieAssurance compagnie
            where c.agence.id = :agenceId
              and c.prospection = true
              and c.typeContrat = com.assurance.enums.TypeContrat.FLOTTE
              and (:compagnieId is null or compagnie.id = :compagnieId)
              and (:dateDu is null or c.createdAt >= :dateDu)
              and (:dateAuExclusive is null or c.createdAt < :dateAuExclusive)
              and (:numeroDevis is null or
                    lower(coalesce(c.numeroDevis, '')) like concat('%', :numeroDevis, '%') or
                    lower(coalesce(c.numeroPolice, '')) like concat('%', :numeroDevis, '%'))
              and (:search is null or
                    lower(coalesce(c.numeroDossier, '')) like concat('%', :search, '%') or
                    lower(coalesce(compagnie.code, '')) like concat('%', :search, '%') or
                    lower(coalesce(compagnie.nom, '')) like concat('%', :search, '%') or
                    exists (
                        select 1 from ContratClient cc
                        where cc.contrat = c and (
                            lower(coalesce(cc.client.codeClient, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.cin, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.rc, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.raisonSociale, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.nom, '')) like concat('%', :search, '%') or
                            lower(coalesce(cc.client.prenom, '')) like concat('%', :search, '%')
                        )
                    )
              )
            """)
    Page<Long> searchProspectionIds(
            @Param("agenceId") Long agenceId,
            @Param("compagnieId") Long compagnieId,
            @Param("dateDu") LocalDateTime dateDu,
            @Param("dateAuExclusive") LocalDateTime dateAuExclusive,
            @Param("search") String search,
            @Param("numeroDevis") String numeroDevis,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "agence",
            "compagnieAssurance",
            "convention"
    })
    Optional<Contrat> findByAgenceIdAndId(Long agenceId, Long id);

    @Query("select c.contratOrigine.id from Contrat c where c.agence.id = :agenceId and c.id = :id")
    Optional<Long> findOrigineIdByAgenceIdAndId(@Param("agenceId") Long agenceId, @Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Contrat c where c.agence.id = :agenceId and c.id = :id")
    Optional<Contrat> findByAgenceIdAndIdForUpdate(@Param("agenceId") Long agenceId, @Param("id") Long id);

    Optional<Contrat> findFirstByAgenceIdAndContratOrigineIdAndStatutAndBrouillonTrueOrderByCreatedAtDesc(
            Long agenceId,
            Long contratOrigineId,
            StatutContrat statut
    );

    boolean existsByAgenceIdAndNumeroContrat(Long agenceId, String numeroContrat);

    boolean existsByAgenceIdAndNumeroContratAndIdNot(Long agenceId, String numeroContrat, Long id);

    boolean existsByAgenceIdAndNumeroDossier(Long agenceId, String numeroDossier);

    boolean existsByAgenceIdAndNumeroDevis(Long agenceId, String numeroDevis);

    @Query("""
            select c.numeroDevis
            from Contrat c
            where c.agence.id = :agenceId
              and c.numeroDevis is not null
              and upper(c.numeroDevis) like concat(:prefix, '%')
            """)
    List<String> findNumeroDevisByAgenceIdAndPrefix(@Param("agenceId") Long agenceId, @Param("prefix") String prefix);

    @Query(value = """
            select c.id
            from Contrat c
            left join c.compagnieAssurance ca
            where c.agence.id = :agenceId
              and c.prospection = false
              and c.brouillon = false
              and c.statut = com.assurance.enums.StatutContrat.ACTIVE
              and c.dateEcheance between :dateDu and :dateAu
              and (:compagnieId is null or ca.id = :compagnieId)
              and (:typeContrat is null or c.typeContrat = :typeContrat)
              and (
                    :search is null
                    or lower(coalesce(c.numeroDossier, '')) like concat('%', :search, '%')
                    or lower(coalesce(c.numeroContrat, '')) like concat('%', :search, '%')
                    or lower(coalesce(c.numeroPolice, '')) like concat('%', :search, '%')
                    or lower(coalesce(ca.nom, '')) like concat('%', :search, '%')
                    or lower(coalesce(ca.code, '')) like concat('%', :search, '%')
                    or exists (
                        select 1
                        from ContratClient cc
                        join cc.client cl
                        where cc.contrat = c
                          and (
                                lower(coalesce(cl.codeClient, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.rc, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.cin, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.ice, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.telephone, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.raisonSociale, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.nom, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.prenom, '')) like concat('%', :search, '%')
                          )
                    )
                    or exists (
                        select 1
                        from Vehicule v
                        left join v.marque m
                        where v.contrat = c
                          and (
                                lower(coalesce(v.immatriculation, '')) like concat('%', :search, '%')
                                or lower(coalesce(m.libelle, '')) like concat('%', :search, '%')
                          )
                    )
              )
            order by c.dateEcheance asc, c.numeroDossier asc, c.id asc
            """, countQuery = """
            select count(c.id)
            from Contrat c
            left join c.compagnieAssurance ca
            where c.agence.id = :agenceId
              and c.prospection = false
              and c.brouillon = false
              and c.statut = com.assurance.enums.StatutContrat.ACTIVE
              and c.dateEcheance between :dateDu and :dateAu
              and (:compagnieId is null or ca.id = :compagnieId)
              and (:typeContrat is null or c.typeContrat = :typeContrat)
              and (
                    :search is null
                    or lower(coalesce(c.numeroDossier, '')) like concat('%', :search, '%')
                    or lower(coalesce(c.numeroContrat, '')) like concat('%', :search, '%')
                    or lower(coalesce(c.numeroPolice, '')) like concat('%', :search, '%')
                    or lower(coalesce(ca.nom, '')) like concat('%', :search, '%')
                    or lower(coalesce(ca.code, '')) like concat('%', :search, '%')
                    or exists (
                        select 1
                        from ContratClient cc
                        join cc.client cl
                        where cc.contrat = c
                          and (
                                lower(coalesce(cl.codeClient, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.rc, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.cin, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.ice, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.telephone, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.raisonSociale, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.nom, '')) like concat('%', :search, '%')
                                or lower(coalesce(cl.prenom, '')) like concat('%', :search, '%')
                          )
                    )
                    or exists (
                        select 1
                        from Vehicule v
                        left join v.marque m
                        where v.contrat = c
                          and (
                                lower(coalesce(v.immatriculation, '')) like concat('%', :search, '%')
                                or lower(coalesce(m.libelle, '')) like concat('%', :search, '%')
                          )
                    )
              )
            """)
    Page<Long> findAutomobileEcheanceIds(
            @Param("agenceId") Long agenceId,
            @Param("dateDu") java.time.LocalDate dateDu,
            @Param("dateAu") java.time.LocalDate dateAu,
            @Param("compagnieId") Long compagnieId,
            @Param("typeContrat") TypeContrat typeContrat,
            @Param("search") String search,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "compagnieAssurance",
            "payeurPrime",
            "groupeFacturation",
            "clients",
            "clients.client"
    })
    @Query("""
            select distinct contrat
            from Contrat contrat
            left join contrat.clients lien
            where contrat.agence.id = :agenceId
              and contrat.statut <> com.assurance.enums.StatutContrat.DRAFT
              and (
                    lien.client.id = :clientId
                    or contrat.payeurPrime.id = :clientId
              )
            order by contrat.createdAt desc, contrat.id desc
            """)
    List<Contrat> findForClientCrm(
            @Param("agenceId") Long agenceId,
            @Param("clientId") Long clientId
    );
}
