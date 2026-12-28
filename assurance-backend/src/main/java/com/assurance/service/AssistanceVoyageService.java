package com.assurance.service;

import com.assurance.activity.ActivityAction;
import com.assurance.activity.AssistanceActivity;
import com.assurance.activity.BusinessActivityRecorder;
import com.assurance.dto.request.CreateAssistanceVoyageRequest;
import com.assurance.dto.request.CreateClientRequest;
import com.assurance.dto.request.QuoteAssistanceVoyageRequest;
import com.assurance.dto.request.SaveAssistanceVoyageDraftSectionRequest;
import com.assurance.dto.response.AssistanceDraftResponse;
import com.assurance.dto.response.AssistanceVoyageCreationResponse;
import com.assurance.dto.response.AssistanceVoyageQuoteResponse;
import com.assurance.entity.Agence;
import com.assurance.entity.AssistanceContrat;
import com.assurance.entity.BrancheAssurance;
import com.assurance.entity.Client;
import com.assurance.entity.CodePromoAssistance;
import com.assurance.entity.CompagnieAssistance;
import com.assurance.entity.Contrat;
import com.assurance.entity.ContratClient;
import com.assurance.entity.ElementFacturable;
import com.assurance.entity.MouvementContrat;
import com.assurance.entity.LigneTarificationAssistance;
import com.assurance.entity.ProduitAssistance;
import com.assurance.entity.TarifProduitAssistance;
import com.assurance.entity.TypeMouvementContrat;
import com.assurance.enums.ModeFacturationContrat;
import com.assurance.enums.NatureElementFacturable;
import com.assurance.enums.RoleClientContrat;
import com.assurance.enums.StatutContrat;
import com.assurance.enums.StatutElementFacturable;
import com.assurance.enums.StatutMouvementContrat;
import com.assurance.enums.TypeClient;
import com.assurance.enums.TypeContrat;
import com.assurance.enums.TypePayeurPrime;
import com.assurance.exception.BadRequestException;
import com.assurance.exception.ResourceNotFoundException;
import com.assurance.repository.AgenceRepository;
import com.assurance.repository.AssistanceContratRepository;
import com.assurance.repository.BrancheAssuranceRepository;
import com.assurance.repository.ClientRepository;
import com.assurance.repository.CompagnieAssistanceRepository;
import com.assurance.repository.ContratClientRepository;
import com.assurance.repository.ContratRepository;
import com.assurance.repository.ElementFacturableRepository;
import com.assurance.repository.MouvementContratRepository;
import com.assurance.repository.LigneTarificationAssistanceRepository;
import com.assurance.repository.ProduitAssistanceRepository;
import com.assurance.repository.TypeMouvementContratRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AssistanceVoyageService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final AgenceRepository agenceRepository;
    private final BrancheAssuranceRepository brancheAssuranceRepository;
    private final CompagnieAssistanceRepository compagnieAssistanceRepository;
    private final ProduitAssistanceRepository produitAssistanceRepository;
    private final ContratRepository contratRepository;
    private final ContratClientRepository contratClientRepository;
    private final ClientRepository clientRepository;
    private final ClientService clientService;
    private final TarifProduitAssistanceService tarifProduitAssistanceService;
    private final CodePromoAssistanceService codePromoAssistanceService;
    private final TypeMouvementContratRepository typeMouvementContratRepository;
    private final MouvementContratRepository mouvementContratRepository;
    private final AssistanceContratRepository assistanceContratRepository;
    private final ElementFacturableRepository elementFacturableRepository;
    private final LigneTarificationAssistanceRepository ligneTarificationAssistanceRepository;
    private final AssistanceQuittanceService assistanceQuittanceService;
    private final ContractDirectModificationPolicy directModificationPolicy;
    private final BusinessActivityRecorder activityRecorder;
    private final AssistanceActivity assistanceActivity;

    @Transactional(readOnly = true)
    public AssistanceVoyageQuoteResponse quote(QuoteAssistanceVoyageRequest request) {
        validateDuration(request.getDureeMois());
        if (request.getDatesNaissanceAssures() == null || request.getDatesNaissanceAssures().isEmpty()) {
            throw new BadRequestException("Au moins une date de naissance d'assuré est obligatoire");
        }
        CompagnieAssistance compagnie = compagnieAssistanceRepository.findForProductionById(com.assurance.security.TenantContext.getCurrentAgence(), request.getCompagnieAssistanceId())
                .filter(item -> Boolean.TRUE.equals(item.getActif()))
                .orElseThrow(() -> new BadRequestException("Compagnie d'assistance inactive ou introuvable"));
        ProduitAssistance produit = produitAssistanceRepository.findById(request.getProduitAssistanceId())
                .filter(item -> Boolean.TRUE.equals(item.getActif()))
                .orElseThrow(() -> new BadRequestException("Produit d'assistance inactif ou introuvable"));
        validateProduct(compagnie, produit);
        Pricing pricing = price(
                produit,
                request.getDateEffet(),
                request.getDureeMois(),
                request.getDatesNaissanceAssures(),
                request.getCodePromo()
        );
        return AssistanceVoyageQuoteResponse.builder()
                .dateEcheance(request.getDateEffet().plusMonths(request.getDureeMois()).minusDays(1))
                .primeNette(pricing.net())
                .primeTotale(pricing.total())
                .montantReduction(pricing.reduction())
                .lignes(pricing.lines().stream()
                        .map(line -> AssistanceVoyageQuoteResponse.Ligne.builder()
                                .assureIndex(line.insuredIndex())
                                .age(line.age())
                                .tarifId(line.tariff().getId())
                                .primeNette(line.net())
                                .primeTotale(line.total())
                                .montantReduction(line.reduction())
                                .build())
                        .toList())
                .build();
    }

    @Transactional
    public AssistanceVoyageCreationResponse create(Long agenceId, CreateAssistanceVoyageRequest request) {
        return activityRecorder.perform(() -> createInternal(agenceId, request, null, null), response ->
                AssistanceActivity.command(null, assistanceActivity.capture(agenceId, response.getContratId()),
                        ActivityAction.CREATED, "Assistance voyage créée", "ASSISTANCE_TRAVEL_CREATE"));
    }

    @Transactional
    public AssistanceDraftResponse saveDraftSection(
            Long agenceId,
            Long contratId,
            String section,
            SaveAssistanceVoyageDraftSectionRequest request
    ) {
        var before = contratId == null ? null : assistanceActivity.capture(agenceId, contratId);
        return activityRecorder.perform(() -> saveDraftSectionRecord(agenceId, contratId, section, request), response ->
                AssistanceActivity.command(before, assistanceActivity.capture(agenceId, response.getContratId()),
                        before == null ? ActivityAction.CREATED : ActivityAction.SAVED,
                        "Brouillon assistance voyage - " + ("souscripteur".equals(response.getSectionEnregistree()) ? "Souscripteur" : "Assures"),
                        "ASSISTANCE_TRAVEL_DRAFT_SECTION"));
    }

    private AssistanceDraftResponse saveDraftSectionRecord(Long agenceId, Long contratId, String section,
            SaveAssistanceVoyageDraftSectionRequest request) {
        CompagnieAssistance compagnie = compagnieAssistanceRepository.findForProductionById(agenceId, request.getCompagnieAssistanceId())
                .filter(item -> Boolean.TRUE.equals(item.getActif()))
                .orElseThrow(() -> new BadRequestException("Compagnie d'assistance inactive ou introuvable"));
        ProduitAssistance produit = produitAssistanceRepository.findById(request.getProduitAssistanceId())
                .filter(item -> Boolean.TRUE.equals(item.getActif()))
                .orElseThrow(() -> new BadRequestException("Produit d'assistance inactif ou introuvable"));
        validateProduct(compagnie, produit);

        Contrat draft = contratId == null
                ? createDraftContract(agenceId)
                : requireDraftContract(agenceId, contratId, "Assistance Voyage");
        upsertDraftAssistance(draft, compagnie, produit, "Assistance Voyage");

        String normalizedSection = section == null ? "" : section.trim().toLowerCase(Locale.ROOT);
        List<Client> savedClients;
        if ("souscripteur".equals(normalizedSection)) {
            Client subscriber = resolvePerson(agenceId, request.getSouscripteur(), "souscripteur", true);
            replaceClientRole(draft, RoleClientContrat.SOUSCRIPTEUR, List.of(subscriber));
            savedClients = List.of(subscriber);
        } else if ("assures".equals(normalizedSection)) {
            Client subscriber = requireDraftClient(draft, RoleClientContrat.SOUSCRIPTEUR, "souscripteur");
            List<Client> insuredPeople;
            if (Boolean.TRUE.equals(request.getAssureIdentiqueSouscripteur())) {
                if (subscriber.getTypeClient() != TypeClient.PERSONNE_PHYSIQUE) {
                    throw new BadRequestException("Une personne morale ne peut pas être une personne assurée");
                }
                insuredPeople = List.of(subscriber);
            } else {
                insuredPeople = resolveInsuredPeople(agenceId, request.getAssures());
            }
            replaceClientRole(draft, RoleClientContrat.BENEFICIAIRE, insuredPeople);
            savedClients = insuredPeople;
        } else {
            throw new BadRequestException("Section de brouillon d'assistance voyage inconnue");
        }

        return AssistanceDraftResponse.builder()
                .contratId(draft.getId())
                .numeroDossier(draft.getNumeroDossier())
                .sectionEnregistree(normalizedSection)
                .clientIds(savedClients.stream().map(Client::getId).toList())
                .build();
    }

    @Transactional
    public AssistanceVoyageCreationResponse finalizeDraft(
            Long agenceId,
            Long contratId,
            CreateAssistanceVoyageRequest request
    ) {
        var before = assistanceActivity.capture(agenceId, contratId);
        return activityRecorder.perform(() -> finalizeDraftRecord(agenceId, contratId, request), response ->
                AssistanceActivity.command(before, assistanceActivity.capture(agenceId, response.getContratId()),
                        ActivityAction.VALIDATED, "Assistance voyage validée", "ASSISTANCE_TRAVEL_FINALIZE"));
    }

    private AssistanceVoyageCreationResponse finalizeDraftRecord(Long agenceId, Long contratId,
            CreateAssistanceVoyageRequest request) {
        Contrat draft = requireDraftContract(agenceId, contratId, "Assistance Voyage");
        requireDraftClient(draft, RoleClientContrat.SOUSCRIPTEUR, "souscripteur");
        requireDraftClient(draft, RoleClientContrat.BENEFICIAIRE, "personne assurée");
        AssistanceVoyageCreationResponse response = createInternal(agenceId, request, null, null);
        assistanceContratRepository.deleteAll(
                assistanceContratRepository.findByContratIdOrderByCreatedAtDesc(draft.getId())
        );
        assistanceContratRepository.flush();
        contratClientRepository.deleteByContratId(draft.getId());
        contratClientRepository.flush();
        draft.getAssistances().clear();
        draft.getClients().clear();
        contratRepository.delete(draft);
        contratRepository.flush();
        return response;
    }

    @Transactional
    public AssistanceVoyageCreationResponse renew(
            Long agenceId,
            Long contratOrigineId,
            CreateAssistanceVoyageRequest request
    ) {
        return activityRecorder.perform(() -> renewRecord(agenceId, contratOrigineId, request), response ->
                AssistanceActivity.command(null, assistanceActivity.capture(agenceId, response.getContratId()),
                        ActivityAction.RENEWED, "Assistance voyage renouvelee", "ASSISTANCE_TRAVEL_RENEW"));
    }

    private AssistanceVoyageCreationResponse renewRecord(Long agenceId, Long contratOrigineId,
            CreateAssistanceVoyageRequest request) {
        Contrat source = contratRepository.findByAgenceIdAndIdForUpdate(agenceId, contratOrigineId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratOrigineId));
        AssistanceContrat sourceAssistance = requireRenewableAssistance(source, "Assistance Voyage");
        validateRenewalPeriod(sourceAssistance, request.getDateEffet());
        return createInternal(agenceId, request, source, sourceAssistance);
    }

    private AssistanceVoyageCreationResponse createInternal(
            Long agenceId,
            CreateAssistanceVoyageRequest request,
            Contrat source,
            AssistanceContrat sourceAssistance
    ) {
        validateRequest(request);
        if (contratRepository.existsByAgenceIdAndNumeroContrat(agenceId, request.getNumeroContrat().trim())) {
            throw new BadRequestException("Numéro de contrat déjà utilisé pour cette agence");
        }

        Agence agence = agenceRepository.findById(agenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Agence", agenceId));
        BrancheAssurance branche = brancheAssuranceRepository.findByCodeIgnoreCase("ASSISTANCE")
                .orElseThrow(() -> new BadRequestException("La branche Assistance n'est pas configurée"));
        CompagnieAssistance compagnie = compagnieAssistanceRepository.findForProductionById(agenceId, request.getCompagnieAssistanceId())
                .filter(item -> Boolean.TRUE.equals(item.getActif()))
                .orElseThrow(() -> new BadRequestException("Compagnie d'assistance inactive ou introuvable"));
        ProduitAssistance produit = produitAssistanceRepository.findById(request.getProduitAssistanceId())
                .filter(item -> Boolean.TRUE.equals(item.getActif()))
                .orElseThrow(() -> new BadRequestException("Produit d'assistance inactif ou introuvable"));
        validateProduct(compagnie, produit);

        LocalDate dateEcheance = request.getDateEffet().plusMonths(request.getDureeMois()).minusDays(1);

        Client souscripteur = resolvePerson(agenceId, request.getSouscripteur(), "souscripteur", true);
        boolean souscripteurAssure = Boolean.TRUE.equals(request.getAssureIdentiqueSouscripteur());
        if (souscripteurAssure && souscripteur.getTypeClient() != TypeClient.PERSONNE_PHYSIQUE) {
            throw new BadRequestException("Une personne morale ne peut pas être une personne assurée");
        }
        List<Client> assures = souscripteurAssure
                ? List.of(souscripteur)
                : resolveInsuredPeople(agenceId, request.getAssures());
        Pricing pricing = price(
                produit,
                request.getDateEffet(),
                request.getDureeMois(),
                assures.stream().map(Client::getDateNaissance).toList(),
                request.getCodePromo()
        );
        Client payeur = resolvePayer(agenceId, request, souscripteur, assures);

        Contrat contrat = Contrat.builder()
                .agence(agence)
                .contratOrigine(source)
                .brancheAssurance(branche)
                .typeContrat(TypeContrat.PARTICULIER)
                .statut(StatutContrat.ACTIVE)
                .numeroContrat(request.getNumeroContrat().trim())
                .numeroPolice(request.getNumeroContrat().trim())
                .dateEffet(request.getDateEffet())
                .dateEcheance(dateEcheance)
                .typeRenouvellement("ferme")
                .periodicite(durationLabel(request.getDureeMois()))
                .typePayeurPrime(payeur.getId().equals(souscripteur.getId())
                        ? TypePayeurPrime.SOUSCRIPTEUR
                        : TypePayeurPrime.TIERS_MANDATE)
                .payeurPrime(payeur.getId().equals(souscripteur.getId()) ? null : payeur)
                .modeFacturation(ModeFacturationContrat.DIRECTE)
                .nombreVehicules(0)
                .nombreRemorques(0)
                .assistance(true)
                .brouillon(false)
                .build();
        contrat = contratRepository.save(contrat);
        contrat.setNumeroDossier(String.format(
                Locale.ROOT,
                "AST-%02d-%06d",
                Math.floorMod(request.getDateEffet().getYear(), 100),
                contrat.getId()
        ));
        contrat = contratRepository.save(contrat);

        linkClient(contrat, souscripteur, RoleClientContrat.SOUSCRIPTEUR, true);
        for (int index = 0; index < assures.size(); index++) {
            linkClient(contrat, assures.get(index), RoleClientContrat.BENEFICIAIRE, index == 0);
        }

        boolean renewal = source != null;
        String movementCode = renewal
                ? MouvementContratService.CODE_RENOUVELLEMENT
                : MouvementContratService.CODE_AFFAIRE_NOUVELLE;
        TypeMouvementContrat typeMouvement = typeMouvementContratRepository
                .findByCodeIgnoreCase(movementCode)
                .orElseThrow(() -> new BadRequestException("Le type de mouvement " + movementCode + " n'est pas configuré"));
        MouvementContrat mouvement = mouvementContratRepository.save(MouvementContrat.builder()
                .agence(agence)
                .contrat(contrat)
                .contratOrigine(source)
                .typeMouvement(typeMouvement)
                .statut(StatutMouvementContrat.VALIDE)
                .numeroMouvement(renewal ? nextMovementNumber(source) : "1")
                .dateEffet(request.getDateEffet())
                .dateEcheance(dateEcheance)
                .dateValidation(LocalDate.now())
                .primeNette(ZERO)
                .taxe(ZERO)
                .taxeParafiscale(ZERO)
                .accessoire(ZERO)
                .cnpac(ZERO)
                .primeTotale(ZERO)
                .notes(renewal
                        ? "Renouvellement d'une assistance voyage"
                        : "Création d'une assistance voyage")
                .build());

        AssistanceContrat assistance = assistanceContratRepository.save(AssistanceContrat.builder()
                .brancheAssurance(branche)
                .contrat(contrat)
                .assistanceOrigine(sourceAssistance)
                .mouvementContrat(mouvement)
                .compagnieAssistance(compagnie)
                .produitAssistance(produit)
                .tarifProduitAssistance(singleTariff(pricing.lines()))
                .produit(produit.getLibelle())
                .libelleReleve(optionalLabel(request.getLibelleReleve()))
                .dateSouscription(LocalDate.now())
                .dateEffet(request.getDateEffet())
                .dateEcheance(dateEcheance)
                .duree(request.getDureeMois())
                .unite("MOIS")
                .numeroDossier(contrat.getNumeroDossier())
                .numeroPoliceContrat(request.getNumeroContrat().trim())
                .numeroContratOuQuittance(request.getNumeroContrat().trim())
                .typeQuittance(renewal ? "RENOUVELLEMENT" : "AFFAIRE_NOUVELLE")
                .codePromo(normalizedPromo(request.getCodePromo()))
                .montantReduction(pricing.reduction())
                .primeNette(pricing.net())
                .primeTotale(pricing.total())
                .actif(true)
                .build());

        for (PricingLine line : pricing.lines()) {
            ligneTarificationAssistanceRepository.save(LigneTarificationAssistance.builder()
                    .assistanceContrat(assistance)
                    .assure(assures.get(line.insuredIndex()))
                    .tarifProduitAssistance(line.tariff())
                    .age(line.age())
                    .coefficientDuree(line.durationCoefficient())
                    .montantBaseHt(line.baseNet())
                    .montantBaseTtc(line.baseTotal())
                    .montantReduction(line.reduction())
                    .primeNette(line.net())
                    .primeTotale(line.total())
                    .build());
        }

        ElementFacturable element = elementFacturableRepository.save(ElementFacturable.builder()
                .agence(agence)
                .contrat(contrat)
                .mouvementContrat(mouvement)
                .nature(NatureElementFacturable.ASSISTANCE)
                .statut(StatutElementFacturable.A_QUITTANCER)
                .referenceSource(String.valueOf(assistance.getId()))
                .libelle("Assistance voyage - " + produit.getLibelle())
                .libelleReleve(assistance.getLibelleReleve())
                .dateDebut(request.getDateEffet())
                .dateFin(dateEcheance)
                .primeNette(pricing.net())
                .taxe(pricing.total().subtract(pricing.net()).max(ZERO))
                .taxeParafiscale(ZERO)
                .accessoire(ZERO)
                .cnpac(ZERO)
                .primeTotale(pricing.total())
                .actif(true)
                .build());
        assistance.setElementFacturable(element);
        assistance = assistanceContratRepository.save(assistance);
        assistanceQuittanceService.synchroniser(assistance);

        if (renewal) {
            source.setRenouvele(true);
            source.setStatut(StatutContrat.RENEWED);
            contratRepository.save(source);
        }

        return AssistanceVoyageCreationResponse.builder()
                .contratId(contrat.getId())
                .assistanceId(assistance.getId())
                .codeClient(souscripteur.getCodeClient())
                .numeroDossier(contrat.getNumeroDossier())
                .numeroContrat(contrat.getNumeroContrat())
                .dateEffet(contrat.getDateEffet())
                .dateEcheance(contrat.getDateEcheance())
                .primeNette(pricing.net())
                .primeTotale(pricing.total())
                .montantReduction(pricing.reduction())
                .build();
    }

    private AssistanceContrat requireRenewableAssistance(Contrat source, String expectedType) {
        if (source.getBrancheAssurance() == null
                || !"ASSISTANCE".equalsIgnoreCase(source.getBrancheAssurance().getCode())) {
            throw new BadRequestException("Ce dossier n'est pas une assistance autonome");
        }
        if (source.getStatut() != StatutContrat.ACTIVE || Boolean.TRUE.equals(source.getRenouvele())) {
            throw new BadRequestException("Cette assistance a déjà été renouvelée ou n'est plus active");
        }
        return assistanceContratRepository.findByContratIdAndActifTrueOrderByCreatedAtDesc(source.getId())
                .stream()
                .filter(item -> item.getProduitAssistance() != null
                        && expectedType.equalsIgnoreCase(item.getProduitAssistance().getType()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Aucune assistance voyage active n'est liée à ce dossier"));
    }

    private void validateRenewalPeriod(AssistanceContrat source, LocalDate newEffectiveDate) {
        if (source.getDateEcheance() == null) {
            throw new BadRequestException("La date d'échéance de l'assistance d'origine est manquante");
        }
        if (newEffectiveDate == null || !newEffectiveDate.isAfter(source.getDateEcheance())) {
            throw new BadRequestException("La nouvelle date d'effet doit être postérieure à l'échéance actuelle");
        }
    }

    private String nextMovementNumber(Contrat source) {
        int highest = 0;
        int count = 0;
        Set<Long> visited = new HashSet<>();
        Contrat current = source;
        while (current != null && current.getId() != null && visited.add(current.getId())) {
            List<MouvementContrat> movements = mouvementContratRepository
                    .findByContratIdOrderByCreatedAtDesc(current.getId()).stream()
                    .filter(item -> item.getStatut() != StatutMouvementContrat.ANNULE)
                    .toList();
            count += movements.size();
            highest = Math.max(highest, movements.stream()
                    .map(MouvementContrat::getNumeroMouvement)
                    .map(this::positiveMovementNumber)
                    .max(Integer::compareTo)
                    .orElse(0));
            current = current.getContratOrigine();
        }
        return String.valueOf(Math.max(highest, count) + 1);
    }

    private int positiveMovementNumber(String value) {
        if (value == null || !value.trim().matches("\\d+")) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(value.trim()));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    @Transactional
    public AssistanceVoyageCreationResponse update(
            Long agenceId,
            Long contratId,
            CreateAssistanceVoyageRequest request
    ) {
        var before = assistanceActivity.capture(agenceId, contratId);
        return activityRecorder.perform(() -> updateRecord(agenceId, contratId, request), response ->
                AssistanceActivity.command(before, assistanceActivity.capture(agenceId, response.getContratId()),
                        ActivityAction.UPDATED, "Assistance voyage modifiée", "ASSISTANCE_TRAVEL_UPDATE"));
    }

    private AssistanceVoyageCreationResponse updateRecord(Long agenceId, Long contratId, CreateAssistanceVoyageRequest request) {
        validateRequest(request);
        Contrat contrat = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        if (contrat.getBrancheAssurance() == null
                || !"ASSISTANCE".equalsIgnoreCase(contrat.getBrancheAssurance().getCode())) {
            throw new BadRequestException("Ce dossier n'est pas une assistance voyage");
        }
        directModificationPolicy.assertAllowed(agenceId, contrat);
        if (contratRepository.existsByAgenceIdAndNumeroContratAndIdNot(
                agenceId,
                request.getNumeroContrat().trim(),
                contratId
        )) {
            throw new BadRequestException("Numéro de contrat déjà utilisé pour cette agence");
        }

        AssistanceContrat assistance = assistanceContratRepository
                .findByContratIdAndActifTrueOrderByCreatedAtDesc(contratId)
                .stream()
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Aucune assistance voyage active n'est liée à ce dossier"));
        ElementFacturable element = assistance.getElementFacturable();
        if (element == null || element.getStatut() != StatutElementFacturable.A_QUITTANCER) {
            throw new BadRequestException("Cette assistance a déjà été quittancée et ne peut plus être modifiée directement");
        }

        CompagnieAssistance compagnie = compagnieAssistanceRepository.findForProductionById(agenceId, request.getCompagnieAssistanceId())
                .filter(item -> Boolean.TRUE.equals(item.getActif()))
                .orElseThrow(() -> new BadRequestException("Compagnie d'assistance inactive ou introuvable"));
        ProduitAssistance produit = produitAssistanceRepository.findById(request.getProduitAssistanceId())
                .filter(item -> Boolean.TRUE.equals(item.getActif()))
                .orElseThrow(() -> new BadRequestException("Produit d'assistance inactif ou introuvable"));
        validateProduct(compagnie, produit);

        Client souscripteur = resolvePerson(agenceId, request.getSouscripteur(), "souscripteur", true);
        boolean souscripteurAssure = Boolean.TRUE.equals(request.getAssureIdentiqueSouscripteur());
        if (souscripteurAssure && souscripteur.getTypeClient() != TypeClient.PERSONNE_PHYSIQUE) {
            throw new BadRequestException("Une personne morale ne peut pas être une personne assurée");
        }
        List<Client> assures = souscripteurAssure
                ? List.of(souscripteur)
                : resolveInsuredPeople(agenceId, request.getAssures());
        Pricing pricing = price(
                produit,
                request.getDateEffet(),
                request.getDureeMois(),
                assures.stream().map(Client::getDateNaissance).toList(),
                request.getCodePromo()
        );
        Client payeur = resolvePayer(agenceId, request, souscripteur, assures);
        LocalDate dateEcheance = request.getDateEffet().plusMonths(request.getDureeMois()).minusDays(1);

        contrat.setNumeroContrat(request.getNumeroContrat().trim());
        contrat.setNumeroPolice(request.getNumeroContrat().trim());
        contrat.setDateEffet(request.getDateEffet());
        contrat.setDateEcheance(dateEcheance);
        contrat.setPeriodicite(durationLabel(request.getDureeMois()));
        contrat.setTypePayeurPrime(payeur.getId().equals(souscripteur.getId())
                ? TypePayeurPrime.SOUSCRIPTEUR
                : TypePayeurPrime.TIERS_MANDATE);
        contrat.setPayeurPrime(payeur.getId().equals(souscripteur.getId()) ? null : payeur);
        contratRepository.save(contrat);

        contratClientRepository.deleteByContratId(contratId);
        contratClientRepository.flush();
        contrat.getClients().clear();
        linkClient(contrat, souscripteur, RoleClientContrat.SOUSCRIPTEUR, true);
        for (int index = 0; index < assures.size(); index++) {
            linkClient(contrat, assures.get(index), RoleClientContrat.BENEFICIAIRE, index == 0);
        }

        MouvementContrat mouvement = assistance.getMouvementContrat();
        if (mouvement == null) {
            throw new BadRequestException("Le mouvement initial de l'assistance est introuvable");
        }
        mouvement.setDateEffet(request.getDateEffet());
        mouvement.setDateEcheance(dateEcheance);
        mouvementContratRepository.save(mouvement);

        assistance.setCompagnieAssistance(compagnie);
        assistance.setBrancheAssurance(contrat.getBrancheAssurance());
        assistance.setProduitAssistance(produit);
        assistance.setTarifProduitAssistance(singleTariff(pricing.lines()));
        assistance.setProduit(produit.getLibelle());
        assistance.setLibelleReleve(optionalLabel(request.getLibelleReleve()));
        assistance.setDateEffet(request.getDateEffet());
        assistance.setDateEcheance(dateEcheance);
        assistance.setDuree(request.getDureeMois());
        assistance.setUnite("MOIS");
        assistance.setNumeroPoliceContrat(request.getNumeroContrat().trim());
        assistance.setNumeroContratOuQuittance(request.getNumeroContrat().trim());
        assistance.setCodePromo(normalizedPromo(request.getCodePromo()));
        assistance.setMontantReduction(pricing.reduction());
        assistance.setPrimeNette(pricing.net());
        assistance.setPrimeTotale(pricing.total());
        assistanceContratRepository.save(assistance);

        ligneTarificationAssistanceRepository.deleteByAssistanceContratId(assistance.getId());
        ligneTarificationAssistanceRepository.flush();
        for (PricingLine line : pricing.lines()) {
            ligneTarificationAssistanceRepository.save(LigneTarificationAssistance.builder()
                    .assistanceContrat(assistance)
                    .assure(assures.get(line.insuredIndex()))
                    .tarifProduitAssistance(line.tariff())
                    .age(line.age())
                    .coefficientDuree(line.durationCoefficient())
                    .montantBaseHt(line.baseNet())
                    .montantBaseTtc(line.baseTotal())
                    .montantReduction(line.reduction())
                    .primeNette(line.net())
                    .primeTotale(line.total())
                    .build());
        }

        element.setLibelle("Assistance voyage - " + produit.getLibelle());
        element.setLibelleReleve(assistance.getLibelleReleve());
        element.setDateDebut(request.getDateEffet());
        element.setDateFin(dateEcheance);
        element.setPrimeNette(pricing.net());
        element.setTaxe(pricing.total().subtract(pricing.net()).max(ZERO));
        element.setPrimeTotale(pricing.total());
        elementFacturableRepository.save(element);

        return AssistanceVoyageCreationResponse.builder()
                .contratId(contrat.getId())
                .assistanceId(assistance.getId())
                .codeClient(souscripteur.getCodeClient())
                .numeroDossier(contrat.getNumeroDossier())
                .numeroContrat(contrat.getNumeroContrat())
                .dateEffet(contrat.getDateEffet())
                .dateEcheance(contrat.getDateEcheance())
                .primeNette(pricing.net())
                .primeTotale(pricing.total())
                .montantReduction(pricing.reduction())
                .build();
    }

    private void validateRequest(CreateAssistanceVoyageRequest request) {
        validateDuration(request.getDureeMois());
    }

    private void validateDuration(int durationMonths) {
        if (durationMonths < 6
                || durationMonths > 60
                || (durationMonths != 6 && durationMonths % 12 != 0)) {
            throw new BadRequestException("La durée doit être de 6 mois ou de 1 à 5 ans");
        }
    }

    private void validateProduct(CompagnieAssistance compagnie, ProduitAssistance produit) {
        if (produit.getCompagnieAssistance() == null
                || !compagnie.getId().equals(produit.getCompagnieAssistance().getId())) {
            throw new BadRequestException("Le produit ne correspond pas à la compagnie sélectionnée");
        }
        if (!"Assistance Voyage".equalsIgnoreCase(produit.getType())) {
            throw new BadRequestException("Le produit sélectionné n'est pas un produit Assistance Voyage");
        }
    }

    private List<Client> resolveInsuredPeople(
            Long agenceId,
            List<CreateAssistanceVoyageRequest.Personne> requests
    ) {
        Map<Long, Client> unique = new LinkedHashMap<>();
        for (CreateAssistanceVoyageRequest.Personne request : requests == null
                ? List.<CreateAssistanceVoyageRequest.Personne>of()
                : requests) {
            Client client = resolvePerson(agenceId, request, "assuré", false);
            unique.put(client.getId(), client);
        }
        if (unique.isEmpty()) {
            throw new BadRequestException("Au moins une personne assurée est obligatoire");
        }
        return new ArrayList<>(unique.values());
    }

    private Client resolvePerson(
            Long agenceId,
            CreateAssistanceVoyageRequest.Personne person,
            String role,
            boolean allowLegalEntity
    ) {
        if (person == null) {
            throw new BadRequestException("Les informations du " + role + " sont obligatoires");
        }
        Client client;
        if (person.getClientId() != null) {
            client = clientRepository.findByAgenceIdAndId(agenceId, person.getClientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Client", person.getClientId()));
            if (person.getDocumentValidite() != null) {
                if (hasText(client.getPassport()) && !hasText(client.getCin())) {
                    client.setPassportValidite(person.getDocumentValidite());
                } else if (hasText(client.getCin())) {
                    client.setCinValidite(person.getDocumentValidite());
                }
                client = clientRepository.save(client);
            }
        } else {
            validateNewPerson(person.getClient(), role, allowLegalEntity);
            client = clientService.createEntity(agenceId, person.getClient());
        }
        validatePersonProfile(client, role, allowLegalEntity);
        return client;
    }

    private void validateNewPerson(CreateClientRequest request, String role, boolean allowLegalEntity) {
        if (request == null) {
            throw new BadRequestException("Sélectionnez ou renseignez le " + role);
        }
        if (request.getTypeClient() == TypeClient.PERSONNE_MORALE) {
            if (!allowLegalEntity) {
                throw new BadRequestException("Le " + role + " doit être une personne physique");
            }
            if (!hasText(request.getRaisonSociale()) || !hasText(request.getRc())) {
                throw new BadRequestException("La raison sociale et le RC du " + role + " sont obligatoires");
            }
            return;
        }
        if (request.getTypeClient() != TypeClient.PERSONNE_PHYSIQUE) {
            throw new BadRequestException("Le " + role + " doit être une personne physique");
        }
        if (!hasText(request.getCin()) && !hasText(request.getPassport())) {
            throw new BadRequestException("Le CIN ou le passeport du " + role + " est obligatoire");
        }
        validateIdentityValidity(
                request.getCin(),
                request.getCinValidite(),
                request.getPassport(),
                request.getPassportValidite(),
                role
        );
    }

    private void validatePersonProfile(Client client, String role, boolean allowLegalEntity) {
        if (client.getTypeClient() == TypeClient.PERSONNE_MORALE) {
            if (!allowLegalEntity
                    || !hasText(client.getRaisonSociale())
                    || !hasText(client.getRc())
                    || !hasText(client.getAdresse())
                    || client.getVille() == null
                    || !hasText(client.getTelephone())) {
                throw new BadRequestException("Le profil du " + role
                        + " doit contenir la raison sociale, le RC, l'adresse et le téléphone");
            }
            return;
        }
        if (client.getTypeClient() != TypeClient.PERSONNE_PHYSIQUE
                || !hasText(client.getPrenom())
                || !hasText(client.getNom())
                || (!hasText(client.getCin()) && !hasText(client.getPassport()))
                || client.getDateNaissance() == null
                || !hasText(client.getNationalite())
                || !hasText(client.getAdresse())
                || client.getVille() == null
                || !hasText(client.getTelephone())) {
            throw new BadRequestException("Le profil du " + role
                    + " doit contenir le nom, le document d'identité, la naissance, l'adresse et le téléphone");
        }
        validateIdentityValidity(
                client.getCin(),
                client.getCinValidite(),
                client.getPassport(),
                client.getPassportValidite(),
                role
        );
    }

    private void validateIdentityValidity(
            String cin,
            LocalDate cinValidite,
            String passport,
            LocalDate passportValidite,
            String role
    ) {
        LocalDate validite = hasText(passport) && !hasText(cin) ? passportValidite : cinValidite;
        String document = hasText(passport) && !hasText(cin) ? "passeport" : "CIN";
        if (validite == null) {
            throw new BadRequestException("La date de validité du " + document + " du " + role + " est obligatoire");
        }
        if (validite.isBefore(LocalDate.now())) {
            throw new BadRequestException("Le " + document + " du " + role + " est expiré");
        }
    }

    private Client resolvePayer(
            Long agenceId,
            CreateAssistanceVoyageRequest request,
            Client subscriber,
            List<Client> insuredPeople
    ) {
        if (request.getTypePayeurPrime() != null) {
            if (request.getTypePayeurPrime() == TypePayeurPrime.SOUSCRIPTEUR) {
                return subscriber;
            }
            if (request.getTypePayeurPrime() != TypePayeurPrime.TIERS_MANDATE) {
                throw new BadRequestException("Le type de payeur sélectionné n'est pas autorisé");
            }
            if (request.getPayeurPrimeClientId() == null) {
                throw new BadRequestException("Sélectionnez l'autre payeur");
            }
            return clientRepository.findByAgenceIdAndId(agenceId, request.getPayeurPrimeClientId())
                    .orElseThrow(() -> new BadRequestException("Le payeur sélectionné est introuvable"));
        }

        Integer payerIndex = request.getPayeurIndex();
        if (payerIndex == null || payerIndex < 0) {
            return subscriber;
        }
        if (payerIndex >= insuredPeople.size()) {
            throw new BadRequestException("Payeur sélectionné invalide");
        }
        return insuredPeople.get(payerIndex);
    }

    private void linkClient(Contrat contrat, Client client, RoleClientContrat role, boolean principal) {
        ContratClient link = contratClientRepository.save(ContratClient.builder()
                .contrat(contrat)
                .client(client)
                .role(role)
                .principalPourRole(principal)
                .build());
        contrat.getClients().add(link);
    }

    private Contrat createDraftContract(Long agenceId) {
        Agence agence = agenceRepository.findById(agenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Agence", agenceId));
        BrancheAssurance branche = brancheAssuranceRepository.findByCodeIgnoreCase("ASSISTANCE")
                .orElseThrow(() -> new BadRequestException("La branche Assistance n'est pas configurée"));
        return contratRepository.save(Contrat.builder()
                .agence(agence)
                .brancheAssurance(branche)
                .typeContrat(TypeContrat.PARTICULIER)
                .statut(StatutContrat.DRAFT)
                .nombreVehicules(0)
                .nombreRemorques(0)
                .assistance(true)
                .brouillon(true)
                .prospection(false)
                .build());
    }

    private Contrat requireDraftContract(Long agenceId, Long contratId, String expectedType) {
        Contrat draft = contratRepository.findByAgenceIdAndId(agenceId, contratId)
                .orElseThrow(() -> new ResourceNotFoundException("Contrat", contratId));
        if (draft.getStatut() != StatutContrat.DRAFT || !Boolean.TRUE.equals(draft.getBrouillon())
                || draft.getBrancheAssurance() == null
                || !"ASSISTANCE".equalsIgnoreCase(draft.getBrancheAssurance().getCode())) {
            throw new BadRequestException("Ce dossier n'est pas un brouillon d'assistance modifiable");
        }
        AssistanceContrat assistance = assistanceContratRepository
                .findByContratIdAndActifTrueOrderByCreatedAtDesc(contratId)
                .stream()
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Le contexte du brouillon d'assistance est introuvable"));
        String type = assistance.getProduitAssistance() == null
                ? assistance.getProduit()
                : assistance.getProduitAssistance().getType();
        if (!expectedType.equalsIgnoreCase(type)) {
            throw new BadRequestException("Le type du brouillon d'assistance ne correspond pas à cet écran");
        }
        return draft;
    }

    private void upsertDraftAssistance(
            Contrat draft,
            CompagnieAssistance compagnie,
            ProduitAssistance produit,
            String type
    ) {
        AssistanceContrat assistance = assistanceContratRepository
                .findByContratIdAndActifTrueOrderByCreatedAtDesc(draft.getId())
                .stream()
                .findFirst()
                .orElseGet(() -> AssistanceContrat.builder()
                        .brancheAssurance(draft.getBrancheAssurance())
                        .contrat(draft)
                        .actif(true)
                        .build());
        assistance.setCompagnieAssistance(compagnie);
        assistance.setProduitAssistance(produit);
        assistance.setProduit(produit == null ? type : produit.getLibelle());
        assistanceContratRepository.save(assistance);
    }

    private Client requireDraftClient(Contrat draft, RoleClientContrat role, String label) {
        return contratClientRepository.findByContratIdAndRole(draft.getId(), role)
                .stream()
                .filter(link -> Boolean.TRUE.equals(link.getPrincipalPourRole()))
                .map(ContratClient::getClient)
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Enregistrez d'abord le " + label));
    }

    private void replaceClientRole(Contrat draft, RoleClientContrat role, List<Client> clients) {
        List<ContratClient> existing = contratClientRepository.findByContratIdAndRole(draft.getId(), role);
        contratClientRepository.deleteAll(existing);
        contratClientRepository.flush();
        draft.getClients().removeIf(link -> link.getRole() == role);
        for (int index = 0; index < clients.size(); index++) {
            linkClient(draft, clients.get(index), role, index == 0);
        }
    }

    private Pricing price(
            ProduitAssistance produit,
            LocalDate effectiveDate,
            int durationMonths,
            List<LocalDate> birthDates,
            String submittedPromo
    ) {
        CodePromoAssistance promo = codePromoAssistanceService.resolve(produit, submittedPromo, effectiveDate);
        BigDecimal factor = promo == null
                ? BigDecimal.ONE
                : BigDecimal.ONE.subtract(
                        promo.getTauxReduction().divide(BigDecimal.valueOf(100), 8, RoundingMode.HALF_UP)
                );
        BigDecimal durationCoefficient = durationMonths == 6
                ? BigDecimal.ONE
                : BigDecimal.valueOf(durationMonths / 12L);
        List<PricingLine> lines = new ArrayList<>();
        for (int index = 0; index < birthDates.size(); index++) {
            LocalDate birthDate = birthDates.get(index);
            if (birthDate == null || birthDate.isAfter(effectiveDate)) {
                throw new BadRequestException("Date de naissance invalide pour l'assuré " + (index + 1));
            }
            int age = Period.between(birthDate, effectiveDate).getYears();
            TarifProduitAssistance tariff = tarifProduitAssistanceService.resolveTravelTarif(
                    produit,
                    effectiveDate,
                    durationMonths,
                    age
            );
            if (tariff == null) {
                throw new BadRequestException("Aucun tarif actif pour l'assuré " + (index + 1)
                        + " (" + age + " ans, " + durationLabel(durationMonths) + ")");
            }
            BigDecimal baseNet = money(tariff.getMontantHt().multiply(durationCoefficient));
            BigDecimal baseTotal = money(tariff.getMontantTtc().multiply(durationCoefficient));
            BigDecimal net = money(baseNet.multiply(factor));
            BigDecimal total = money(baseTotal.multiply(factor));
            lines.add(new PricingLine(
                    index,
                    age,
                    tariff,
                    durationCoefficient,
                    baseNet,
                    baseTotal,
                    net,
                    total,
                    money(baseTotal.subtract(total))
            ));
        }
        BigDecimal net = lines.stream().map(PricingLine::net).reduce(ZERO, BigDecimal::add);
        BigDecimal total = lines.stream().map(PricingLine::total).reduce(ZERO, BigDecimal::add);
        BigDecimal reduction = lines.stream().map(PricingLine::reduction).reduce(ZERO, BigDecimal::add);
        return new Pricing(money(net), money(total), money(reduction), lines);
    }

    private String durationLabel(int months) {
        return months == 6 ? "6 mois" : (months / 12) + " an" + (months > 12 ? "s" : "");
    }

    private TarifProduitAssistance singleTariff(List<PricingLine> lines) {
        TarifProduitAssistance first = lines.get(0).tariff();
        return lines.stream().allMatch(line -> line.tariff().getId().equals(first.getId())) ? first : null;
    }

    private String normalizedPromo(String value) {
        return hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : null;
    }

    private String optionalLabel(String value) {
        return value == null || value.isBlank() ? null : value.trim().replaceAll("[\\r\\n]+", " ");
    }

    private BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private record Pricing(BigDecimal net, BigDecimal total, BigDecimal reduction, List<PricingLine> lines) {
    }

    private record PricingLine(
            int insuredIndex,
            int age,
            TarifProduitAssistance tariff,
            BigDecimal durationCoefficient,
            BigDecimal baseNet,
            BigDecimal baseTotal,
            BigDecimal net,
            BigDecimal total,
            BigDecimal reduction
    ) {
    }
}
